'use strict';

const get = id => document.getElementById(id);
const money = (value, currency = 'COP') => new Intl.NumberFormat(currency === 'COP' ? 'es-CO' : 'es-ES', {
  style: 'currency', currency, maximumFractionDigits: currency === 'COP' ? 0 : 2
}).format(value);
const normalize = value => String(value || '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '');
const resultStatus = get('selection-status');
const form = get('preferences');
const profileFields = ['chest', 'waist', 'hip', 'height', 'fit', 'size-top', 'size-bottom', 'body-type', 'skin-tone',
  'undertone', 'color-season', 'preferred-colors', 'avoided-colors', 'favorite-styles', 'avoided-garments'];
const profileKey = 'stylist-academic-profile-v1';
let inventory = [];
let basket = new Map();
let current = null;
let criteria = null;
let variant = 0;
let busy = false;
let replacements = new Map();
let account = null;
let weatherContext = '';

function node(tag, text, className) {
  const element = document.createElement(tag);
  if (text !== undefined && text !== null) element.textContent = text;
  if (className) element.className = className;
  return element;
}

function button(text, className, handler) {
  const element = node('button', text, className);
  element.type = 'button';
  element.addEventListener('click', handler);
  return element;
}

async function request(path, method = 'GET', body) {
  const options = { method, credentials: 'same-origin' };
  const unsafe = !['GET', 'HEAD', 'OPTIONS'].includes(method.toUpperCase());
  if (unsafe) {
    // Spring Security crea la cookie CSRF al consultar este endpoint.
    // Se obtiene antes de registro, login, guardado de perfil y cierre de sesión.
    const csrfResponse = await fetch('./api/auth/csrf', { credentials: 'same-origin' });
    if (!csrfResponse.ok) throw new Error('No fue posible preparar la sesión segura. Recarga la página e inténtalo de nuevo.');
  }
  if (body !== undefined) {
    const token = document.cookie.split('; ').find(value => value.startsWith('XSRF-TOKEN='))?.split('=').slice(1).join('=');
    options.headers = { 'Content-Type': 'application/json' };
    if (token) options.headers['X-XSRF-TOKEN'] = decodeURIComponent(token);
    options.body = JSON.stringify(body);
  }
  const response = await fetch('./api/' + path, options);
  if (response.status === 204 || response.status === 201) return null;
  const data = await response.json().catch(() => {
    throw new Error('Abre la dirección de la aplicación que sirve Spring Boot. Por defecto es http://localhost:3000.');
  });
  if (!response.ok) throw new Error(data.mensaje || 'No pudimos completar la solicitud. Inténtalo de nuevo.');
  return data;
}

const api = (path, body) => request(path, body === undefined ? 'GET' : 'POST', body);

function activeProfile(index) {
  const number = id => get(id).value === '' ? null : Number(get(id).value);
  return {
    solicitud: [
      get('prompt').value.trim(),
      get('favorite-styles').value && 'Estilos preferidos: ' + get('favorite-styles').value,
      get('preferred-colors').value && 'Colores preferidos: ' + get('preferred-colors').value,
      get('skin-tone').value && 'Tono de piel: ' + get('skin-tone').value,
      get('undertone').value && 'Subtono: ' + get('undertone').value,
      get('color-season').value && 'Colorimetría: ' + get('color-season').value,
      get('body-type').value && 'Tipo de cuerpo: ' + get('body-type').value,
      get('avoided-garments').value && 'Sin ' + get('avoided-garments').value,
      weatherContext
    ].filter(Boolean).join('. '),
    ocasion: document.querySelector('#occasions [aria-pressed=true]')?.textContent || '',
    seccion: get('section').value,
    moneda: get('currency').value,
    presupuesto: number('budget'),
    pecho: number('chest'), cintura: number('waist'), cadera: number('hip'), estatura: number('height'),
    ajuste: get('fit').value, tallaSuperior: get('size-top').value, tallaInferior: get('size-bottom').value,
    excluir: [get('color').value, ...get('avoided-colors').value.split(',')]
      .map(value => value.trim()).filter(Boolean),
    material: get('material').value.trim(), variante: index
  };
}

function imageFor(product) {
  const category = normalize(product.categoria);
  if (category.includes('camisa') && !category.includes('camiseta')) return 'shirt';
  if (category.includes('chaqueta') || category.includes('abrigo')) return 'blazer';
  if (category.includes('sudadera')) return 'sweater';
  if (category.includes('vestido') || category.includes('falda')) return 'dress';
  if (category.includes('bolso') || category.includes('mochila')) return 'bag';
  if (category.includes('pantalon') || category.includes('jean')) return normalize(product.nombre).includes('vaquer') ? 'jeans' : 'trousers';
  return 'tee';
}

function photo(product) {
  const image = node('img', '', 'photo');
  image.src = product.imagenUrl || './images/' + imageFor(product) + '.webp';
  image.alt = product.imagenUrl ? product.nombre : 'Referencia ilustrativa de ' + String(product.categoria || 'prenda').toLowerCase();
  image.loading = 'lazy';
  image.width = 360;
  image.height = 360;
  return image;
}

function stockText(product) {
  return product.stock ? product.stock + ' unidades disponibles' : 'Agotado';
}

function detail(product, piece) {
  const dialog = get('detail');
  const header = node('div', '', 'dialog-head');
  const title = node('h2', product.nombre);
  title.id = 'detail-title';
  header.append(title, button('Cerrar', 'secondary', () => dialog.close()));
  const attributes = node('dl');
  const pairs = [
    ['Referencia', product.sku], ['Talla', product.talla + ' · ' + product.sistema],
    ['Color', product.color], ['Sección', product.seccion], ['Composición', product.material],
    ['Precio', money(product.precio, product.moneda)], ['Stock', stockText(product)]
  ];
  for (const [key, value] of Object.entries({
    'Pecho': product.pecho, 'Cintura': product.cintura, 'Cadera': product.cadera,
    'Largo': product.largo, 'Entrepierna': product.entrepierna, 'Ancho': product.ancho, 'Fondo': product.fondo
  })) {
    if (value != null) pairs.push([key + ' de la prenda', value + ' cm']);
  }
  for (const [key, value] of pairs) {
    const field = node('div');
    field.append(node('dt', key), node('dd', value));
    attributes.append(field);
  }
  dialog.replaceChildren(header, photo(product), attributes,
    node('p', product.imagenUrl ? 'Fotografía del catálogo.' : 'Imagen ilustrativa de la categoría.', 'hint'));
  if (piece) dialog.append(node('p', piece.ajuste + ' Confianza: ' + piece.confianza.toLowerCase() + '.', 'hint'));
  dialog.showModal();
}

function productCard(product, piece) {
  const card = node('article', '', 'card');
  const picture = button('', 'image-button', () => detail(product, piece));
  picture.setAttribute('aria-label', 'Ver ficha de ' + product.nombre);
  picture.append(photo(product), node('span', piece ? piece.tipo : product.seccion, 'kind'));
  const body = node('div', '', 'card-body');
  body.append(button(product.nombre, 'card-title', () => detail(product, piece)));
  body.append(node('span', 'Talla ' + product.talla + ' · ' + product.color, 'metadata'));
  body.append(node('span', money(product.precio, product.moneda), 'price'));
  if (piece) {
    body.append(node('span', piece.confianza === 'No aplica' ? 'Talla única' : 'Ajuste: ' + piece.confianza.toLowerCase(), 'hint'));
    const replace = button('↔ Cambiar prenda', 'replace', () => change(piece));
    replace.setAttribute('aria-label', 'Cambiar prenda: ' + product.nombre);
    body.append(replace);
  } else {
    body.append(node('span', stockText(product), 'hint'));
    const add = button('Añadir a la cesta', 'replace', () => addToBasket(product));
    add.disabled = product.stock <= 0;
    body.append(add);
  }
  card.append(picture, body);
  return card;
}

function basketCard(product) {
  const card = node('article', '', 'basket-line');
  card.append(photo(product));
  const body = node('div', '', 'basket-line-body');
  body.append(node('strong', product.nombre), node('span', product.talla + ' · ' + product.color, 'metadata'),
    node('strong', money(product.precio, product.moneda), 'price'));
  body.append(button('Quitar', 'text-button', () => removeFromBasket(product.id)));
  card.append(body);
  return card;
}

function displayBasket() {
  const products = [...basket.values()];
  get('basket-items').replaceChildren(...products.map(basketCard));
  get('basket-count').textContent = products.length + (products.length === 1 ? ' prenda' : ' prendas');
  const currency = products[0]?.moneda || get('basket-currency').value || 'COP';
  const total = products.reduce((sum, product) => sum + Number(product.precio), 0);
  get('basket-total').textContent = money(total, currency);
  get('complete-basket').disabled = busy || products.length === 0;
  if (!products.length) {
    get('basket-status').textContent = 'Añade prendas desde el catálogo para comenzar.';
    get('basket-suggestions').replaceChildren();
  }
}

function addToBasket(product) {
  if (basket.has(product.id)) {
    get('basket-status').textContent = 'Esta prenda ya está en tu cesta.';
    return;
  }
  if (basket.size >= 4) {
    get('basket-status').textContent = 'La cesta admite hasta cuatro prendas por conjunto.';
    return;
  }
  const currency = basket.values().next().value?.moneda;
  if (currency && currency !== product.moneda) {
    get('basket-status').textContent = 'No mezcles monedas en una misma cesta. Vacía la selección o elige otra prenda.';
    return;
  }
  basket.set(product.id, product);
  const previousCurrency = get('basket-currency').value;
  get('basket-currency').value = product.moneda || 'COP';
  get('currency').value = product.moneda || 'COP';
  updateCurrencyFields();
  updateBasketBudget(previousCurrency !== get('basket-currency').value);
  displayBasket();
  get('basket-status').textContent = product.nombre + ' se añadió a tu cesta.';
}

function removeFromBasket(id) {
  basket.delete(id);
  displayBasket();
  if (basket.size) get('basket-status').textContent = 'Prenda retirada. Puedes completar de nuevo tu look.';
}

async function completeBasket() {
  if (busy || basket.size === 0) return;
  const currency = get('basket-currency').value;
  get('currency').value = currency;
  get('budget').value = get('basket-budget').value;
  const profile = activeProfile(0);
  pending(true);
  get('basket-status').textContent = 'Buscando prendas que complementen tu selección…';
  try {
    const data = await api('cesta/completar', { perfil: profile, ids: [...basket.keys()] });
    const selected = new Set(basket.keys());
    const suggestions = data.piezas.filter(piece => !selected.has(piece.prenda.id));
    get('basket-suggestions').replaceChildren(...suggestions.map(piece => productCard(piece.prenda)));
    get('basket-status').textContent = suggestions.length
      ? 'Encontramos ' + suggestions.length + ' complemento(s). Añade los que quieras a tu cesta.'
      : 'Tu selección ya está completa o no encontramos complementos adicionales dentro del presupuesto.';
  } catch (error) {
    get('basket-status').textContent = error.message;
  } finally {
    pending(false);
  }
}

function pending(value) {
  busy = value;
  get('outfit').setAttribute('aria-busy', String(value));
  form.querySelector('[type=submit]').disabled = value;
  get('again').disabled = value || !current?.piezas.length;
  get('stock').disabled = value;
  get('complete-basket').disabled = value || basket.size === 0;
  get('clear-profile').disabled = value;
  document.querySelectorAll('.replace').forEach(element => { element.disabled = value; });
}

function display(data) {
  current = data;
  get('outfit').replaceChildren(...data.piezas.map(piece => productCard(piece.prenda, piece)));
  const hasOutfit = Boolean(data.piezas.length);
  get('result-info').hidden = !hasOutfit;
  resultStatus.textContent = hasOutfit ? '' : data.descripcion;
  if (!hasOutfit) return;
  get('explanation').textContent = data.descripcion;
  const currency = data.piezas[0].prenda.moneda || 'COP';
  get('method').textContent = data.modo + ' · Límite ' + money(data.limite, currency);
  get('total').textContent = money(data.total, currency);
  get('feedback-status').textContent = '';
  document.querySelectorAll('[data-feedback]').forEach(element => { element.disabled = false; });
}

function persist() {
  try {
    if (!get('save-profile').checked) localStorage.removeItem(profileKey);
    else localStorage.setItem(profileKey, JSON.stringify(Object.fromEntries(profileFields.map(id => [id, get(id).value]))));
  } catch {
    get('save-profile').checked = false;
  }
}

function restore() {
  try {
    const stored = JSON.parse(localStorage.getItem(profileKey));
    if (stored && typeof stored === 'object') {
      profileFields.forEach(id => { if (typeof stored[id] === 'string') get(id).value = stored[id]; });
      get('save-profile').checked = true;
    }
  } catch { /* Storage is optional. */ }
}

async function generate(index) {
  if (busy || !form.reportValidity()) return;
  const profile = activeProfile(index);
  pending(true);
  resultStatus.textContent = 'Buscando combinaciones disponibles…';
  try {
    const data = await api('conjuntos', profile);
    variant = index;
    criteria = profile;
    replacements = new Map();
    display(data);
  } catch (error) {
    resultStatus.textContent = error.message;
  } finally {
    pending(false);
  }
}

async function change(piece) {
  if (busy || !criteria || !current) return;
  const history = replacements.get(piece.tipo) || [];
  pending(true);
  resultStatus.textContent = 'Buscando un reemplazo compatible…';
  try {
    const data = await api('cambios', {
      perfil: criteria, ids: current.piezas.map(item => item.prenda.id),
      cambiar: piece.prenda.id, omitidos: history
    });
    replacements.set(piece.tipo, [...history, piece.prenda.id]);
    display(data);
    resultStatus.textContent = 'Prenda reemplazada. Total y stock recalculados.';
  } catch (error) {
    resultStatus.textContent = error.message;
  } finally {
    pending(false);
  }
}

async function availability() {
  if (busy || !current?.piezas.length) return;
  pending(true);
  try {
    const data = await api('disponibilidad', { ids: current.piezas.map(piece => piece.prenda.id) });
    const currency = current.piezas[0].prenda.moneda || 'COP';
    const withinBudget = data.total <= current.limite;
    resultStatus.textContent = data.disponible && withinBudget
      ? 'Disponibilidad confirmada. Total vigente: ' + money(data.total, currency) + '.'
      : 'El stock o precio cambió. Genera una propuesta nueva para ver opciones disponibles.';
    get('total').textContent = money(data.total, currency);
    for (const piece of current.piezas) {
      const updated = data.prendas.find(p => p.id === piece.prenda.id);
      if (updated) piece.prenda = updated;
    }
    get('outfit').replaceChildren(...current.piezas.map(piece => productCard(piece.prenda, piece)));
  } catch (error) {
    resultStatus.textContent = error.message;
  } finally {
    pending(false);
  }
}

function fillSelect(id, values) {
  const valuesOrdered = [...new Set(values.filter(Boolean))].sort((a, b) => a.localeCompare(b, 'es', { numeric: true }));
  get(id).append(...valuesOrdered.map(value => new Option(value, value)));
}

function filterCatalog() {
  const search = normalize(get('search').value.trim());
  const category = get('category').value;
  const size = get('catalog-size').value;
  const stock = get('in-stock').checked;
  const matches = inventory.filter(p =>
    (!category || p.categoria === category) && (!size || p.talla === size) && (!stock || p.stock > 0) &&
    normalize([p.nombre, p.color, p.material, p.sku].join(' ')).includes(search));
  get('catalog-cards').replaceChildren(...matches.map(p => productCard(p)));
  get('catalog-status').textContent = matches.length
    ? matches.length + ' prendas en el catálogo' : 'No hay prendas que coincidan con la búsqueda.';
}

async function loadInventory() {
  try {
    inventory = await api('catalogo');
    fillSelect('category', inventory.map(p => p.categoria));
    fillSelect('catalog-size', inventory.map(p => p.talla));
    fillSelect('color', inventory.map(p => p.color));
    filterCatalog();
  } catch (error) {
    get('catalog-status').textContent = error.message;
  }
}


function weatherLabel(code) {
  if (code === 0) return 'despejado';
  if ([1, 2, 3].includes(code)) return 'parcialmente nublado';
  if ([45, 48].includes(code)) return 'con niebla';
  if ([51, 53, 55, 56, 57].includes(code)) return 'con llovizna';
  if ([61, 63, 65, 66, 67, 80, 81, 82].includes(code)) return 'lluvioso';
  if ([71, 73, 75, 77, 85, 86].includes(code)) return 'con nieve';
  if ([95, 96, 99].includes(code)) return 'con tormenta';
  return 'variable';
}

async function detectWeather() {
  const status = get('weather-status');
  if (!navigator.geolocation) {
    status.textContent = 'Este navegador no permite consultar la ubicación.';
    return;
  }
  status.textContent = 'Esperando permiso de ubicación…';
  try {
    const position = await new Promise((resolve, reject) =>
      navigator.geolocation.getCurrentPosition(resolve, reject, {
        enableHighAccuracy: false, timeout: 12000, maximumAge: 600000
      }));
    const { latitude, longitude } = position.coords;
    const params = new URLSearchParams({
      latitude: String(latitude), longitude: String(longitude),
      current: 'temperature_2m,precipitation,weather_code', timezone: 'auto'
    });
    const response = await fetch('https://api.open-meteo.com/v1/forecast?' + params.toString());
    if (!response.ok) throw new Error('No se pudo consultar el clima en este momento.');
    const data = await response.json();
    const currentWeather = data.current;
    if (!currentWeather) throw new Error('El proveedor no devolvió condiciones actuales.');
    const description = weatherLabel(currentWeather.weather_code);
    weatherContext = 'Clima actual ' + description + ', temperatura ' +
      Math.round(currentWeather.temperature_2m) + ' °C.';
    status.textContent = 'Preferencia aplicada: ' + weatherContext;
  } catch (error) {
    weatherContext = '';
    status.textContent = error.code === 1 ? 'No se concedió permiso de ubicación.'
      : error.code === 2 ? 'No fue posible determinar tu ubicación.'
      : error.code === 3 ? 'La solicitud de ubicación tardó demasiado.'
      : error.message || 'No se pudo obtener el clima.';
  }
}

function updateCurrencyFields() {
  const isCop = get('currency').value === 'COP';
  get('currency-symbol').textContent = isCop ? '

function updateAccountUI() {
  get('account-label').textContent = account ? account.email : 'Invitado';
  get('account-open').textContent = account ? 'Mi cuenta' : 'Iniciar sesión';
  get('save-account-profile').disabled = !account;
  get('account-logout').hidden = !account;
  get('account-login').hidden = Boolean(account);
  get('account-register').hidden = Boolean(account);
  get('account-password').parentElement.hidden = Boolean(account);
  get('account-email').parentElement.hidden = Boolean(account);
  get('account-email').disabled = Boolean(account);
}

async function loadAccountProfile() {
  const profile = await request('perfil');
  if (!profile) return;
  const hasSavedData = Object.entries(profile).some(([key, value]) =>
    key !== 'coloresPreferidos' && key !== 'coloresEvitados' &&
    key !== 'estilosPreferidos' && key !== 'prendasEvitadas' && value !== null && value !== '');
  if (!hasSavedData) return;
  const assign = (id, value) => { if (value !== null && value !== undefined) get(id).value = value; };
  assign('height', profile.estatura);
  assign('chest', profile.pecho);
  assign('waist', profile.cintura);
  assign('hip', profile.cadera);
  if (profile.monedaPresupuesto) {
    get('currency').value = profile.monedaPresupuesto;
    updateCurrencyFields();
  }
  assign('budget', profile.presupuestoMaximo);
  assign('fit', profile.ajuste);
  assign('size-top', profile.tallaSuperior);
  assign('size-bottom', profile.tallaInferior);
  assign('body-type', profile.tipoCuerpo);
  assign('skin-tone', profile.tonoPiel);
  assign('undertone', profile.subtono);
  assign('color-season', profile.colorimetria);
  assign('preferred-colors', (profile.coloresPreferidos || []).join(', '));
  assign('avoided-colors', (profile.coloresEvitados || []).join(', '));
  assign('favorite-styles', (profile.estilosPreferidos || []).join(', '));
  assign('avoided-garments', (profile.prendasEvitadas || []).join(', '));
  get('account-profile-status').textContent = 'Se cargó tu perfil guardado desde tu cuenta.';
}

async function saveAccountProfile() {
  if (!account) return;
  const number = id => get(id).value === '' ? null : Number(get(id).value);
  const profile = {
    estatura: number('height'), pecho: number('chest'), cintura: number('waist'), cadera: number('hip'),
    tallaSuperior: get('size-top').value || null, tallaInferior: get('size-bottom').value || null,
    sistemaTalla: 'EU', tonoPiel: get('skin-tone').value || null,
    tipoCuerpo: get('body-type').value || null, subtono: get('undertone').value || null,
    colorimetria: get('color-season').value || null,
    coloresPreferidos: get('preferred-colors').value.split(',').map(v => v.trim()).filter(Boolean),
    coloresEvitados: [...get('avoided-colors').value.split(','), get('color').value]
      .map(v => v.trim()).filter(Boolean),
    estilosPreferidos: get('favorite-styles').value.split(',').map(v => v.trim()).filter(Boolean),
    prendasEvitadas: get('avoided-garments').value.split(',').map(v => v.trim()).filter(Boolean),
    presupuestoMinimo: null, presupuestoMaximo: number('budget'),
    monedaPresupuesto: get('currency').value, ajuste: get('fit').value, notas: get('material').value || null
  };
  try {
    await request('perfil', 'PUT', profile);
    get('account-profile-status').textContent = 'Perfil guardado en tu cuenta.';
  } catch (error) {
    get('account-profile-status').textContent = error.message;
  }
}

async function openAccount() {
  get('account-dialog').showModal();
  if (account) {
    get('account-status').textContent = 'Sesión iniciada como ' + account.email + '.';
    return;
  }
  get('account-status').textContent = 'Inicia sesión o crea una cuenta nueva.';
}

async function loginOrRegister(register) {
  const email = get('account-email').value.trim();
  const password = get('account-password').value;
  if (!email || !password) {
    get('account-status').textContent = 'Introduce correo y contraseña.';
    return;
  }
  try {
    if (register) {
      await request('auth/registro', 'POST', { email, password });
    }
    account = await request('auth/login', 'POST', { email, password });
    updateAccountUI();
    get('account-password').value = '';
    get('account-status').textContent = 'Sesión iniciada correctamente.';
    await loadAccountProfile();
    get('account-dialog').close();
  } catch (error) {
    get('account-status').textContent = error.message;
  }
}

async function logout() {
  try {
    await request('auth/logout', 'POST', {});
  } finally {
    account = null;
    updateAccountUI();
    get('account-status').textContent = 'Sesión cerrada.';
    get('account-profile-status').textContent = '';
  }
}

async function loadAccount() {
  try {
    account = await request('auth/me');
    updateAccountUI();
    if (account && account.rol !== 'ROLE_ADMIN') await loadAccountProfile();
  } catch {
    account = null;
    updateAccountUI();
  }
}

document.querySelectorAll('[data-tab]').forEach(tab => tab.addEventListener('click', () => {
  document.querySelectorAll('nav [data-tab]').forEach(other => other.removeAttribute('aria-current'));
  if (tab.closest('nav')) tab.setAttribute('aria-current', 'page');
  get('basket').hidden = tab.dataset.tab !== 'basket';
  get('studio').hidden = tab.dataset.tab !== 'studio';
  get('catalog').hidden = tab.dataset.tab !== 'catalog';
}));

document.querySelectorAll('#occasions button').forEach(chip => chip.addEventListener('click', () => {
  const wasSelected = chip.getAttribute('aria-pressed') === 'true';
  document.querySelectorAll('#occasions button').forEach(other => other.setAttribute('aria-pressed', 'false'));
  if (!wasSelected) chip.setAttribute('aria-pressed', 'true');
}));

form.addEventListener('submit', event => { event.preventDefault(); persist(); generate(0); });
get('again').addEventListener('click', () => generate(variant + 1));
get('stock').addEventListener('click', availability);
get('complete-basket').addEventListener('click', completeBasket);
get('basket-currency').addEventListener('change', () => {
  const selectedCurrency = basket.values().next().value?.moneda;
  if (selectedCurrency && selectedCurrency !== get('basket-currency').value) {
    get('basket-currency').value = selectedCurrency;
    get('basket-status').textContent = 'La moneda debe coincidir con los productos que ya están en tu cesta.';
    return;
  }
  get('currency').value = get('basket-currency').value;
  updateCurrencyFields();
  updateBasketBudget(true);
  displayBasket();
});
get('save-profile').addEventListener('change', persist);
profileFields.forEach(id => get(id).addEventListener('change', persist));
get('save-account-profile').addEventListener('click', saveAccountProfile);
get('clear-profile').addEventListener('click', () => {
  profileFields.forEach(id => { get(id).value = id === 'fit' ? 'Regular' : ''; });
  get('save-profile').checked = false;
  persist();
  current = null;
  criteria = null;
  get('result-info').hidden = true;
  get('outfit').replaceChildren();
  get('again').disabled = true;
  get('account-profile-status').textContent = '';
  resultStatus.textContent = 'Medidas borradas. Puedes generar una selección nueva.';
});
get('search').addEventListener('input', filterCatalog);
['category', 'catalog-size', 'in-stock'].forEach(id => get(id).addEventListener('change', filterCatalog));
get('currency').addEventListener('change', updateCurrencyFields);
get('account-open').addEventListener('click', openAccount);
get('account-close').addEventListener('click', () => get('account-dialog').close());
get('account-form').addEventListener('submit', event => { event.preventDefault(); loginOrRegister(false); });
get('account-register').addEventListener('click', () => loginOrRegister(true));
get('account-logout').addEventListener('click', logout);
get('detect-weather').addEventListener('click', detectWeather);

document.querySelectorAll('[data-feedback]').forEach(element => element.addEventListener('click', async () => {
  const buttons = document.querySelectorAll('[data-feedback]');
  buttons.forEach(item => { item.disabled = true; });
  try {
    await api('opiniones', { util: element.dataset.feedback === 'true' });
    get('feedback-status').textContent = 'Gracias por tu valoración.';
  } catch (error) {
    buttons.forEach(item => { item.disabled = false; });
    get('feedback-status').textContent = error.message;
  }
}));

async function initializeApp() {
  await request('auth/csrf');
  restore();
  updateCurrencyFields();
  updateBasketBudget();
  displayBasket();
  await loadAccount();
  await loadInventory();
  generate(0);
}

if (location.protocol === 'file:') {
  const localApp = node('a', 'http://localhost:3000');
  localApp.href = 'http://localhost:3000';
  resultStatus.replaceChildren('Para usar el catálogo, ejecuta StylistApplication y abre ', localApp, '.');
  get('catalog-status').textContent = resultStatus.textContent;
  get('outfit').setAttribute('aria-busy', 'false');
  form.querySelector('[type=submit]').disabled = true;
} else {
  initializeApp();
}
 : '€';
  get('budget').max = isCop ? '5000000' : '5000';
  get('budget').step = isCop ? '1000' : '0.01';
  get('budget').value = isCop ? '500000' : '150';
}

function updateBasketBudget(reset = false) {
  const isCop = get('basket-currency').value === 'COP';
  const field = get('basket-budget');
  const maximum = isCop ? 5000000 : 5000;
  field.max = String(maximum);
  field.step = isCop ? '1000' : '0.01';
  if (reset || !field.value || Number(field.value) > maximum) {
    field.value = isCop ? '500000' : '150';
  }
}

function updateAccountUI() {
  get('account-label').textContent = account ? account.email : 'Invitado';
  get('account-open').textContent = account ? 'Mi cuenta' : 'Iniciar sesión';
  get('save-account-profile').disabled = !account;
  get('account-logout').hidden = !account;
  get('account-login').hidden = Boolean(account);
  get('account-register').hidden = Boolean(account);
  get('account-password').parentElement.hidden = Boolean(account);
  get('account-email').parentElement.hidden = Boolean(account);
  get('account-email').disabled = Boolean(account);
}

async function loadAccountProfile() {
  const profile = await request('perfil');
  if (!profile) return;
  const hasSavedData = Object.entries(profile).some(([key, value]) =>
    key !== 'coloresPreferidos' && key !== 'coloresEvitados' &&
    key !== 'estilosPreferidos' && key !== 'prendasEvitadas' && value !== null && value !== '');
  if (!hasSavedData) return;
  const assign = (id, value) => { if (value !== null && value !== undefined) get(id).value = value; };
  assign('height', profile.estatura);
  assign('chest', profile.pecho);
  assign('waist', profile.cintura);
  assign('hip', profile.cadera);
  if (profile.monedaPresupuesto) {
    get('currency').value = profile.monedaPresupuesto;
    updateCurrencyFields();
  }
  assign('budget', profile.presupuestoMaximo);
  assign('fit', profile.ajuste);
  assign('size-top', profile.tallaSuperior);
  assign('size-bottom', profile.tallaInferior);
  assign('body-type', profile.tipoCuerpo);
  assign('skin-tone', profile.tonoPiel);
  assign('undertone', profile.subtono);
  assign('color-season', profile.colorimetria);
  assign('preferred-colors', (profile.coloresPreferidos || []).join(', '));
  assign('avoided-colors', (profile.coloresEvitados || []).join(', '));
  assign('favorite-styles', (profile.estilosPreferidos || []).join(', '));
  assign('avoided-garments', (profile.prendasEvitadas || []).join(', '));
  get('account-profile-status').textContent = 'Se cargó tu perfil guardado desde tu cuenta.';
}

async function saveAccountProfile() {
  if (!account) return;
  const number = id => get(id).value === '' ? null : Number(get(id).value);
  const profile = {
    estatura: number('height'), pecho: number('chest'), cintura: number('waist'), cadera: number('hip'),
    tallaSuperior: get('size-top').value || null, tallaInferior: get('size-bottom').value || null,
    sistemaTalla: 'EU', tonoPiel: get('skin-tone').value || null,
    tipoCuerpo: get('body-type').value || null, subtono: get('undertone').value || null,
    colorimetria: get('color-season').value || null,
    coloresPreferidos: get('preferred-colors').value.split(',').map(v => v.trim()).filter(Boolean),
    coloresEvitados: [...get('avoided-colors').value.split(','), get('color').value]
      .map(v => v.trim()).filter(Boolean),
    estilosPreferidos: get('favorite-styles').value.split(',').map(v => v.trim()).filter(Boolean),
    prendasEvitadas: get('avoided-garments').value.split(',').map(v => v.trim()).filter(Boolean),
    presupuestoMinimo: null, presupuestoMaximo: number('budget'),
    monedaPresupuesto: get('currency').value, ajuste: get('fit').value, notas: get('material').value || null
  };
  try {
    await request('perfil', 'PUT', profile);
    get('account-profile-status').textContent = 'Perfil guardado en tu cuenta.';
  } catch (error) {
    get('account-profile-status').textContent = error.message;
  }
}

async function openAccount() {
  get('account-dialog').showModal();
  if (account) {
    get('account-status').textContent = 'Sesión iniciada como ' + account.email + '.';
    return;
  }
  get('account-status').textContent = 'Inicia sesión o crea una cuenta nueva.';
}

async function loginOrRegister(register) {
  const email = get('account-email').value.trim();
  const password = get('account-password').value;
  if (!email || !password) {
    get('account-status').textContent = 'Introduce correo y contraseña.';
    return;
  }
  try {
    if (register) {
      await request('auth/registro', 'POST', { email, password });
    }
    account = await request('auth/login', 'POST', { email, password });
    updateAccountUI();
    get('account-password').value = '';
    get('account-status').textContent = 'Sesión iniciada correctamente.';
    await loadAccountProfile();
    get('account-dialog').close();
  } catch (error) {
    get('account-status').textContent = error.message;
  }
}

async function logout() {
  try {
    await request('auth/logout', 'POST', {});
  } finally {
    account = null;
    updateAccountUI();
    get('account-status').textContent = 'Sesión cerrada.';
    get('account-profile-status').textContent = '';
  }
}

async function loadAccount() {
  try {
    account = await request('auth/me');
    updateAccountUI();
    if (account && account.rol !== 'ROLE_ADMIN') await loadAccountProfile();
  } catch {
    account = null;
    updateAccountUI();
  }
}

document.querySelectorAll('[data-tab]').forEach(tab => tab.addEventListener('click', () => {
  document.querySelectorAll('[data-tab]').forEach(other => other.removeAttribute('aria-current'));
  tab.setAttribute('aria-current', 'page');
  get('basket').hidden = tab.dataset.tab !== 'basket';
  get('studio').hidden = tab.dataset.tab !== 'studio';
  get('catalog').hidden = tab.dataset.tab !== 'catalog';
}));

document.querySelectorAll('#occasions button').forEach(chip => chip.addEventListener('click', () => {
  const wasSelected = chip.getAttribute('aria-pressed') === 'true';
  document.querySelectorAll('#occasions button').forEach(other => other.setAttribute('aria-pressed', 'false'));
  if (!wasSelected) chip.setAttribute('aria-pressed', 'true');
}));

form.addEventListener('submit', event => { event.preventDefault(); persist(); generate(0); });
get('again').addEventListener('click', () => generate(variant + 1));
get('stock').addEventListener('click', availability);
get('complete-basket').addEventListener('click', completeBasket);
get('basket-currency').addEventListener('change', () => {
  get('currency').value = get('basket-currency').value;
  updateCurrencyFields();
  displayBasket();
});
get('save-profile').addEventListener('change', persist);
profileFields.forEach(id => get(id).addEventListener('change', persist));
get('save-account-profile').addEventListener('click', saveAccountProfile);
get('clear-profile').addEventListener('click', () => {
  profileFields.forEach(id => { get(id).value = id === 'fit' ? 'Regular' : ''; });
  get('save-profile').checked = false;
  persist();
  current = null;
  criteria = null;
  get('result-info').hidden = true;
  get('outfit').replaceChildren();
  get('again').disabled = true;
  get('account-profile-status').textContent = '';
  resultStatus.textContent = 'Medidas borradas. Puedes generar una selección nueva.';
});
get('search').addEventListener('input', filterCatalog);
['category', 'catalog-size', 'in-stock'].forEach(id => get(id).addEventListener('change', filterCatalog));
get('currency').addEventListener('change', updateCurrencyFields);
get('account-open').addEventListener('click', openAccount);
get('account-close').addEventListener('click', () => get('account-dialog').close());
get('account-form').addEventListener('submit', event => { event.preventDefault(); loginOrRegister(false); });
get('account-register').addEventListener('click', () => loginOrRegister(true));
get('account-logout').addEventListener('click', logout);
get('detect-weather').addEventListener('click', detectWeather);

document.querySelectorAll('[data-feedback]').forEach(element => element.addEventListener('click', async () => {
  const buttons = document.querySelectorAll('[data-feedback]');
  buttons.forEach(item => { item.disabled = true; });
  try {
    await api('opiniones', { util: element.dataset.feedback === 'true' });
    get('feedback-status').textContent = 'Gracias por tu valoración.';
  } catch (error) {
    buttons.forEach(item => { item.disabled = false; });
    get('feedback-status').textContent = error.message;
  }
}));

async function initializeApp() {
  await request('auth/csrf');
  restore();
  updateCurrencyFields();
  displayBasket();
  await loadAccount();
  await loadInventory();
  generate(0);
}

if (location.protocol === 'file:') {
  const localApp = node('a', 'http://localhost:3000');
  localApp.href = 'http://localhost:3000';
  resultStatus.replaceChildren('Para usar el catálogo, ejecuta StylistApplication y abre ', localApp, '.');
  get('catalog-status').textContent = resultStatus.textContent;
  get('outfit').setAttribute('aria-busy', 'false');
  form.querySelector('[type=submit]').disabled = true;
} else {
  initializeApp();
}
