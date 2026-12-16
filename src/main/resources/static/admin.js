'use strict';

const byId = id => document.getElementById(id);
let credentials = null;
let editingProduct = null;
let products = [];

function message(id, text, error = false) {
  const element = byId(id);
  element.textContent = text;
  element.classList.toggle('error-message', error);
}

function adminHeaders(json = false) {
  const headers = {};
  if (credentials) headers.Authorization = 'Basic ' + btoa(credentials.username + ':' + credentials.password);
  if (json) headers['Content-Type'] = 'application/json';
  return headers;
}

async function adminRequest(url, options = {}) {
  const isFormData = options.body instanceof FormData;
  const response = await fetch(url, {
    ...options,
    headers: { ...adminHeaders(Boolean(options.body) && !isFormData), ...(options.headers || {}) }
  });
  if (response.status === 401 || response.status === 403) {
    credentials = null;
    byId('admin-workspace').hidden = true;
    byId('admin-login').hidden = false;
    throw new Error(response.status === 401
      ? 'Credenciales incorrectas o no configuradas en el servidor.'
      : 'La cuenta no tiene permisos de administrador.');
  }
  if (response.status === 204) return null;
  const data = await response.json().catch(() => null);
  if (!response.ok) throw new Error(data?.mensaje || 'No fue posible completar la operación.');
  return data;
}

async function adminApi(path, options = {}) {
  return adminRequest('./api/admin/productos' + path, options);
}

function field(id) {
  const value = byId(id).value.trim();
  return value === '' ? null : value;
}

function numberField(id) {
  const value = field(id);
  return value === null ? null : Number(value);
}

function clearForm() {
  byId('product-form').reset();
  byId('product-id').value = '';
  byId('section').value = 'Mujer';
  byId('size-system').value = 'EU';
  byId('currency').value = 'COP';
  byId('stock').value = '0';
  byId('active').checked = true;
  byId('form-title').textContent = 'Nuevo producto';
  byId('save-product').textContent = 'Guardar producto';
  byId('cancel-edit').hidden = true;
  editingProduct = null;
}

function buildPayload() {
  const measures = {
    pecho: numberField('measure-bust'),
    cintura: numberField('measure-waist'),
    cadera: numberField('measure-hip'),
    largo: numberField('measure-length'),
    entrepierna: numberField('measure-inseam'),
    hombros: numberField('measure-shoulder'),
    ancho: numberField('measure-width'),
    fondo: numberField('measure-depth'),
    notas: field('measure-notes')
  };
  const hasMeasurements = Object.values(measures).some(value => value !== null);
  return {
    nombre: field('name'),
    seccion: field('section'),
    categoria: field('category'),
    tipoPrenda: field('garment-type'),
    material: field('material'),
    corte: field('cut'),
    patron: field('pattern'),
    estilo: field('style'),
    descripcion: field('description'),
    activo: byId('active').checked,
    colores: [{
      color: field('color'),
      familiaColor: field('color-family'),
      hexadecimal: field('color-hex'),
      temperatura: field('temperature'),
      patron: field('color-pattern'),
      descripcion: null,
      activo: true,
      variantes: [{
        sku: field('sku'),
        talla: field('size'),
        sistemaTalla: field('size-system') || 'EU',
        precio: numberField('price'),
        moneda: field('currency') || 'COP',
        stock: numberField('stock') ?? 0,
        activo: true,
        medidas: hasMeasurements ? measures : null
      }]
    }],
    etiquetas: (field('tags') || '').split(',').map(tag => tag.trim()).filter(Boolean)
  };
}

function fillForm(product) {
  clearForm();
  const color = product.colores?.[0];
  const variant = color?.variantes?.[0];
  const measures = variant?.medidas;
  const values = {
    'product-id': product.id, name: product.nombre, section: product.seccion,
    category: product.categoria, 'garment-type': product.tipoPrenda, material: product.material,
    cut: product.corte, pattern: product.patron, style: product.estilo,
    description: product.descripcion, color: color?.color, 'color-family': color?.familiaColor,
    'color-hex': color?.hexadecimal, temperature: color?.temperatura, 'color-pattern': color?.patron,
    tags: product.etiquetas?.join(', '), sku: variant?.sku, size: variant?.talla,
    'size-system': variant?.sistemaTalla, price: variant?.precio, currency: variant?.moneda,
    stock: variant?.stock, 'measure-bust': measures?.pecho, 'measure-waist': measures?.cintura,
    'measure-hip': measures?.cadera, 'measure-length': measures?.largo,
    'measure-inseam': measures?.entrepierna, 'measure-shoulder': measures?.hombros,
    'measure-width': measures?.ancho, 'measure-depth': measures?.fondo,
    'measure-notes': measures?.notas
  };
  Object.entries(values).forEach(([id, value]) => {
    if (value !== undefined && value !== null) byId(id).value = value;
  });
  byId('active').checked = product.activo;
  byId('form-title').textContent = 'Editar producto';
  byId('save-product').textContent = 'Guardar cambios';
  byId('cancel-edit').hidden = false;
  editingProduct = product;
  byId('product-form').scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function el(tag, text, className) {
  const element = document.createElement(tag);
  if (text !== undefined && text !== null) element.textContent = text;
  if (className) element.className = className;
  return element;
}

function renderProducts() {
  const container = byId('product-list');
  container.replaceChildren();
  if (!products.length) {
    container.append(el('p', 'Todavía no hay productos en el catálogo normalizado.', 'hint'));
    message('list-status', '');
    return;
  }
  message('list-status', products.length + ' productos registrados.');
  products.forEach(product => {
    const card = el('article', null, 'admin-product');
    const title = el('h3', product.nombre);
    const details = el('p', [product.seccion, product.categoria, product.material].filter(Boolean).join(' · '), 'hint');
    const colorNames = (product.colores || []).map(color => color.color).join(', ');
    const variants = (product.colores || []).flatMap(color => color.variantes || []);
    const stock = variants.reduce((sum, variant) => sum + variant.stock, 0);
    const meta = el('p', colorNames + ' · ' + variants.length + ' variantes · ' + stock + ' unidades');
    const state = el('span', product.activo ? 'Activo' : 'Inactivo', product.activo ? 'admin-state' : 'admin-state inactive');
    const photos = el('div', null, 'admin-product-photos');
    (product.imagenes || []).forEach(image => {
      const wrapper = el('div', null, 'admin-product-photo');
      const preview = el('img');
      preview.src = image.url;
      preview.alt = image.nombreOriginal || 'Fotografía del producto';
      const deleteImage = el('button', '×', 'photo-remove');
      deleteImage.type = 'button';
      deleteImage.title = 'Eliminar fotografía';
      deleteImage.addEventListener('click', async () => {
        try {
          await adminRequest('./api/admin/imagenes/' + image.id, { method: 'DELETE' });
          await loadProducts();
        } catch (error) {
          message('list-status', error.message, true);
        }
      });
      wrapper.append(preview, deleteImage);
      photos.append(wrapper);
    });
    const actions = el('div', null, 'admin-product-actions');
    const edit = el('button', 'Editar', 'secondary');
    edit.type = 'button';
    const colorCount = (product.colores || []).length;
    const variantCount = (product.colores || []).reduce((sum, color) => sum + (color.variantes || []).length, 0);
    if (colorCount > 1 || variantCount > 1) {
      edit.disabled = true;
      edit.title = 'La edición visual de productos con varias variaciones estará disponible en la siguiente ampliación.';
    } else {
      edit.addEventListener('click', () => fillForm(product));
    }
    const remove = el('button', 'Eliminar', 'secondary');
    remove.type = 'button';
    remove.addEventListener('click', () => deleteProduct(product));
    actions.append(edit, remove);
    card.append(title, details, meta, state, photos, actions);
    container.append(card);
  });
}

async function loadProducts() {
  message('list-status', 'Cargando productos…');
  try {
    products = await adminApi('');
    await Promise.all(products.map(async product => {
      product.imagenes = await adminRequest('./api/admin/productos/' + product.id + '/imagenes');
    }));
    renderProducts();
  } catch (error) {
    message('list-status', error.message, true);
  }
}

async function deleteProduct(product) {
  if (!confirm('¿Eliminar "' + product.nombre + '" y sus variantes?')) return;
  try {
    await adminApi('/' + product.id, { method: 'DELETE' });
    if (editingProduct?.id === product.id) clearForm();
    await loadProducts();
  } catch (error) {
    message('list-status', error.message, true);
  }
}

byId('login-form').addEventListener('submit', async event => {
  event.preventDefault();
  credentials = { username: byId('admin-user').value.trim(), password: byId('admin-password').value };
  message('login-status', 'Verificando acceso…');
  try {
    await adminApi('');
    byId('admin-login').hidden = true;
    byId('admin-workspace').hidden = false;
    byId('admin-password').value = '';
    await loadProducts();
  } catch (error) {
    credentials = null;
    message('login-status', error.message, true);
  }
});

byId('product-form').addEventListener('submit', async event => {
  event.preventDefault();
  const id = byId('product-id').value;
  const payload = buildPayload();
  message('form-status', id ? 'Guardando cambios…' : 'Creando producto…');
  let saved;
  try {
    saved = await adminApi(id ? '/' + id : '', {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(payload)
    });
  } catch (error) {
    message('form-status', error.message, true);
    return;
  }

  const selectedFiles = [...byId('product-images').files];
  const uploadErrors = [];
  for (let index = 0; index < selectedFiles.length; index++) {
    const formData = new FormData();
    formData.append('file', selectedFiles[index]);
    try {
      await adminRequest('./api/admin/productos/' + saved.id + '/imagenes?principal=' + (index === 0), {
        method: 'POST', body: formData
      });
    } catch (error) {
      uploadErrors.push(selectedFiles[index].name + ': ' + error.message);
    }
  }

  message('form-status', uploadErrors.length
    ? 'Producto guardado, pero algunas imágenes no se pudieron subir: ' + uploadErrors.join(' | ')
    : 'Producto ' + (id ? 'actualizado' : 'creado') +
      ' correctamente' + (selectedFiles.length ? ' con ' + selectedFiles.length + ' imagen(es).' : '.'),
    uploadErrors.length > 0);
  clearForm();
  await loadProducts();
});

byId('cancel-edit').addEventListener('click', clearForm);
byId('refresh').addEventListener('click', loadProducts);
byId('logout').addEventListener('click', () => {
  credentials = null;
  products = [];
  byId('admin-workspace').hidden = true;
  byId('admin-login').hidden = false;
  message('login-status', 'Sesión cerrada.');
  clearForm();
});

