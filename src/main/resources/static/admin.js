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

function csrfHeader() {
  const token = document.cookie.split('; ').find(value => value.startsWith('XSRF-TOKEN='))?.split('=').slice(1).join('=');
  return token ? { 'X-XSRF-TOKEN': decodeURIComponent(token) } : {};
}

async function ensureCsrf() {
  await fetch('./api/auth/csrf', { credentials: 'same-origin' });
}

async function adminRequest(url, options = {}) {
  const isFormData = options.body instanceof FormData;
  const unsafe = !['GET', 'HEAD', 'OPTIONS'].includes((options.method || 'GET').toUpperCase());
  const response = await fetch(url, {
    ...options,
    credentials: 'same-origin',
    headers: {
      ...adminHeaders(Boolean(options.body) && !isFormData),
      ...(unsafe ? csrfHeader() : {}),
      ...(options.headers || {})
    }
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

function makeField(container, labelText, key, type = 'text', value = '', options = {}) {
  const label = document.createElement('label');
  label.append(document.createTextNode(labelText));
  let control;
  if (type === 'textarea') {
    control = document.createElement('textarea');
    control.rows = options.rows || 2;
  } else if (type === 'select') {
    control = document.createElement('select');
    (options.choices || []).forEach(([choice, caption]) => {
      const option = document.createElement('option');
      option.value = choice;
      option.textContent = caption;
      control.append(option);
    });
  } else {
    control = document.createElement('input');
    control.type = type;
  }
  control.dataset.field = key;
  if (options.required) control.required = true;
  if (options.maxlength) control.maxLength = options.maxlength;
  if (options.pattern) control.pattern = options.pattern;
  if (options.min !== undefined) control.min = options.min;
  if (options.step !== undefined) control.step = options.step;
  if (value !== undefined && value !== null) control.value = value;
  label.append(control);
  container.append(label);
  return control;
}

function readField(container, key) {
  const control = container.querySelector('[data-field="' + key + '"]');
  if (!control) return null;
  const value = control.value.trim();
  return value === '' ? null : value;
}

function readNumber(container, key) {
  const value = readField(container, key);
  return value === null ? null : Number(value);
}

function addVariant(colorway, data = {}) {
  const list = colorway.querySelector('.admin-variants');
  const card = document.createElement('section');
  card.className = 'admin-variant';
  const heading = document.createElement('div');
  heading.className = 'admin-card-heading';
  const title = document.createElement('strong');
  title.textContent = 'Talla / variante';
  const remove = document.createElement('button');
  remove.type = 'button';
  remove.className = 'secondary';
  remove.textContent = 'Quitar';
  remove.addEventListener('click', () => card.remove());
  heading.append(title, remove);
  card.append(heading);

  const fields = document.createElement('div');
  fields.className = 'fields';
  makeField(fields, 'SKU', 'sku', 'text', data.sku, { required: true, maxlength: 64 });
  makeField(fields, 'Talla', 'talla', 'text', data.talla, { required: true, maxlength: 20 });
  makeField(fields, 'Sistema de talla', 'sistemaTalla', 'text', data.sistemaTalla || 'EU', { maxlength: 20 });
  makeField(fields, 'Precio', 'precio', 'number', data.precio, { required: true, min: '0', step: '0.01' });
  makeField(fields, 'Moneda', 'moneda', 'select', data.moneda || 'COP', { choices: [['COP', 'COP · Peso colombiano'], ['EUR', 'EUR · Euro']] });
  makeField(fields, 'Stock', 'stock', 'number', data.stock ?? 0, { required: true, min: '0', step: '1' });
  card.append(fields);

  const details = document.createElement('details');
  details.className = 'admin-measurements';
  const summary = document.createElement('summary');
  summary.textContent = 'Medidas de la prenda (cm)';
  details.append(summary);
  const measures = data.medidas || {};
  const measureFields = document.createElement('div');
  measureFields.className = 'fields';
  [
    ['Pecho', 'pecho'], ['Cintura', 'cintura'], ['Cadera', 'cadera'], ['Largo', 'largo'],
    ['Entrepierna', 'entrepierna'], ['Hombros', 'hombros'], ['Ancho', 'ancho'], ['Fondo', 'fondo']
  ].forEach(([label, key]) => makeField(measureFields, label, key, 'number', measures[key], { min: '0', step: '0.1' }));
  makeField(details, 'Notas de medidas', 'notas', 'textarea', measures.notas);
  details.append(measureFields);
  card.append(details);

  list.append(card);
}

function addColorway(data = {}) {
  const list = byId('colorways-list');
  const card = document.createElement('section');
  card.className = 'admin-colorway';
  const heading = document.createElement('div');
  heading.className = 'admin-card-heading';
  const title = document.createElement('h4');
  title.textContent = 'Variación de color';
  const remove = document.createElement('button');
  remove.type = 'button';
  remove.className = 'secondary';
  remove.textContent = 'Quitar color';
  remove.addEventListener('click', () => card.remove());
  heading.append(title, remove);
  card.append(heading);

  const fields = document.createElement('div');
  fields.className = 'fields';
  makeField(fields, 'Color', 'color', 'text', data.color, { required: true, maxlength: 80 });
  makeField(fields, 'Familia de color', 'familiaColor', 'text', data.familiaColor, { maxlength: 50 });
  makeField(fields, 'Código HEX', 'hexadecimal', 'text', data.hexadecimal, { pattern: '#[0-9A-Fa-f]{6}', maxlength: 7 });
  makeField(fields, 'Temperatura', 'temperatura', 'text', data.temperatura, { maxlength: 20 });
  makeField(fields, 'Patrón de esta variación', 'patron', 'text', data.patron, { maxlength: 100 });
  makeField(fields, 'Descripción del color', 'descripcion', 'text', data.descripcion, { maxlength: 300 });
  card.append(fields);

  const variantHeading = document.createElement('div');
  variantHeading.className = 'admin-card-heading';
  const variantTitle = document.createElement('strong');
  variantTitle.textContent = 'Tallas y existencias';
  const add = document.createElement('button');
  add.type = 'button';
  add.className = 'secondary';
  add.textContent = '+ Agregar talla';
  add.addEventListener('click', () => addVariant(card));
  variantHeading.append(variantTitle, add);
  card.append(variantHeading);

  const variants = document.createElement('div');
  variants.className = 'admin-variants';
  card.append(variants);
  list.append(card);
  (data.variantes?.length ? data.variantes : [{}]).forEach(variant => addVariant(card, variant));
}

function clearForm() {
  byId('product-form').reset();
  byId('product-id').value = '';
  byId('section').value = 'Mujer';
  byId('active').checked = true;
  byId('colorways-list').replaceChildren();
  addColorway();
  byId('form-title').textContent = 'Nuevo producto';
  byId('save-product').textContent = 'Guardar producto';
  byId('cancel-edit').hidden = true;
  editingProduct = null;
}

function buildPayload() {
  const colores = [...byId('colorways-list').querySelectorAll('.admin-colorway')].map(colorway => {
    const variantes = [...colorway.querySelectorAll('.admin-variant')].map(variant => {
      const medidas = {};
      ['pecho', 'cintura', 'cadera', 'largo', 'entrepierna', 'hombros', 'ancho', 'fondo'].forEach(key => {
        medidas[key] = readNumber(variant, key);
      });
      medidas.notas = readField(variant, 'notas');
      const hasMeasurements = Object.values(medidas).some(value => value !== null);
      return {
        sku: readField(variant, 'sku'),
        talla: readField(variant, 'talla'),
        sistemaTalla: readField(variant, 'sistemaTalla') || 'EU',
        precio: readNumber(variant, 'precio'),
        moneda: readField(variant, 'moneda') || 'COP',
        stock: readNumber(variant, 'stock') ?? 0,
        activo: true,
        medidas: hasMeasurements ? medidas : null
      };
    });
    return {
      color: readField(colorway, 'color'),
      familiaColor: readField(colorway, 'familiaColor'),
      hexadecimal: readField(colorway, 'hexadecimal'),
      temperatura: readField(colorway, 'temperatura'),
      patron: readField(colorway, 'patron'),
      descripcion: readField(colorway, 'descripcion'),
      activo: true,
      variantes
    };
  });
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
    colores,
    etiquetas: (field('tags') || '').split(',').map(tag => tag.trim()).filter(Boolean)
  };
}

function fillForm(product) {
  clearForm();
  const values = {
    'product-id': product.id, name: product.nombre, section: product.seccion,
    category: product.categoria, 'garment-type': product.tipoPrenda, material: product.material,
    cut: product.corte, pattern: product.patron, style: product.estilo, description: product.descripcion,
    tags: product.etiquetas?.join(', ')
  };
  Object.entries(values).forEach(([id, value]) => {
    if (value !== undefined && value !== null) byId(id).value = value;
  });
  byId('active').checked = product.activo;
  byId('colorways-list').replaceChildren();
  (product.colores?.length ? product.colores : [{}]).forEach(color => addColorway(color));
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
    edit.addEventListener('click', () => fillForm(product));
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

clearForm();
byId('add-colorway').addEventListener('click', () => addColorway());

byId('login-form').addEventListener('submit', async event => {
  event.preventDefault();
  credentials = { username: byId('admin-user').value.trim(), password: byId('admin-password').value };
  message('login-status', 'Verificando acceso…');
  try {
    await ensureCsrf();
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

