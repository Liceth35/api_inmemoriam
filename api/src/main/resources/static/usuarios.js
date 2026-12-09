/* ══════════════════════════════════════════════════════════════════════
   InMemoriam — Cliente REST para Gestión de Usuarios (usuarios.js)
   Conecta con /api/usuarios (GET paginado + búsqueda, GET/{id}, POST, PUT, DELETE)
   ══════════════════════════════════════════════════════════════════════ */

'use strict';

// ── Configuración de origen API ──────────────────────────────────────────
const API_ORIGIN_USUARIOS =
  window.location.protocol === 'file:' ? 'http://localhost:8082' : window.location.origin;
const API_USUARIOS = `${API_ORIGIN_USUARIOS}/api/usuarios`;

// ── Iconos SVG compactos para botones de tabla y detalle ─────────────────
const ICON_EYE   = `<svg class="icon-svg icon-sm" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>`;
const ICON_EDIT  = `<svg class="icon-svg icon-sm" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>`;
const ICON_BAN   = `<svg class="icon-svg icon-sm" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/></svg>`;
const ICON_CHECK = `<svg class="icon-svg icon-sm" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="20 6 9 17 4 12"/></svg>`;
const ICON_TRASH = `<svg class="icon-svg icon-sm" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/></svg>`;

// ── Estado global del módulo de Usuarios ─────────────────────────────────
let usuariosPaginaActual   = 0;
let usuariosTotalPaginas   = 1;
let usuariosTotalRegistros = 0;
let usuarioDetalleId       = null;
let usuarioDetalleActual   = null;
let usuarioPendienteAccion = null; // { id, fisico }
let usuariosCache          = [];
let searchDebounceTimer    = null;

// ════════════════════════════════════════════════════════════════════════
// INICIALIZACIÓN
// ════════════════════════════════════════════════════════════════════════
document.addEventListener('DOMContentLoaded', () => {
  const footerCode = document.getElementById('footerApiUrl');
  if (footerCode) {
    footerCode.textContent = API_USUARIOS;
  }

  const inputBuscar = document.getElementById('usuarioBuscar');
  if (inputBuscar) {
    inputBuscar.addEventListener('keydown', e => {
      if (e.key === 'Enter') {
        e.preventDefault();
        buscarUsuarios();
      }
    });
    inputBuscar.addEventListener('input', () => {
      clearTimeout(searchDebounceTimer);
      searchDebounceTimer = setTimeout(() => cargarUsuarios(0), 320);
    });
  }

  // Cerrar modales con Escape o clic fuera de la caja
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape') {
      cerrarModalUsuario();
      cerrarConfirmUsuario();
      if (typeof cerrarModalForm === 'function') cerrarModalForm();
      if (typeof cerrarModal === 'function') cerrarModal();
    }
  });

  registrarCierrePorBackdrop('usuarioFormModalOverlay', cerrarModalUsuario);
  registrarCierrePorBackdrop('usuarioConfirmOverlay', cerrarConfirmUsuario);
  registrarCierrePorBackdrop('formModalOverlay', () => {
    if (typeof cerrarModalForm === 'function') cerrarModalForm();
  });
  registrarCierrePorBackdrop('modalOverlay', () => {
    if (typeof cerrarModal === 'function') cerrarModal();
  });

  verificarConexionUsuarios();
  cargarUsuarios(0);
});

function registrarCierrePorBackdrop(overlayId, handler) {
  const el = document.getElementById(overlayId);
  if (!el) return;
  el.addEventListener('click', e => {
    if (e.target === el) handler();
  });
}

// ════════════════════════════════════════════════════════════════════════
// CAMBIO DE MÓDULO (USUARIOS / DIFUNTOS)
// ════════════════════════════════════════════════════════════════════════
function cambiarModulo(modulo) {
  const secUsuarios = document.getElementById('moduloUsuarios');
  const secDifuntos = document.getElementById('moduloDifuntos');
  const tabUsuarios = document.getElementById('tabUsuarios');
  const tabDifuntos = document.getElementById('tabDifuntos');
  const footerCode  = document.getElementById('footerApiUrl');

  if (modulo === 'difuntos') {
    secUsuarios.classList.add('hidden');
    secDifuntos.classList.remove('hidden');
    tabUsuarios.classList.remove('active');
    tabDifuntos.classList.add('active');
    if (footerCode) footerCode.textContent = `${API_ORIGIN_USUARIOS}/api/difuntos`;
    if (typeof cargarDifuntos === 'function') {
      cargarDifuntos(typeof paginaActual !== 'undefined' ? paginaActual : 0);
    }
  } else {
    secDifuntos.classList.add('hidden');
    secUsuarios.classList.remove('hidden');
    tabDifuntos.classList.remove('active');
    tabUsuarios.classList.add('active');
    if (footerCode) footerCode.textContent = API_USUARIOS;
    cargarUsuarios(usuariosPaginaActual);
  }
}

// ════════════════════════════════════════════════════════════════════════
// VERIFICAR CONEXIÓN API
// ════════════════════════════════════════════════════════════════════════
async function verificarConexionUsuarios() {
  const dot   = document.getElementById('statusDot');
  const label = document.getElementById('statusLabel');
  try {
    const res = await fetch(`${API_USUARIOS}?page=0&size=1`);
    if (res.ok) {
      dot.className = 'status-dot online';
      const puerto = window.location.port || '8082';
      label.textContent = `API conectada (Puerto ${puerto})`;
    } else {
      throw new Error('Respuesta no OK');
    }
  } catch {
    dot.className = 'status-dot offline';
    label.textContent = 'API sin conexión';
  }
}

// ════════════════════════════════════════════════════════════════════════
// CARGAR LISTADO PAGINADO + BÚSQUEDA Y FILTROS (GET)
// ════════════════════════════════════════════════════════════════════════
async function cargarUsuarios(pagina = 0) {
  const size   = Number(document.getElementById('usuariosPageSize').value);
  const buscar = document.getElementById('usuarioBuscar').value.trim();
  const estado = document.getElementById('usuarioFiltroEstado').value;
  const rol    = document.getElementById('usuarioFiltroRol').value;

  usuariosPaginaActual = pagina;

  mostrarSpinnerUsuarios(true);
  document.getElementById('usuariosTableWrap').style.display = 'none';
  document.getElementById('usuariosPagination').style.display = 'none';
  document.getElementById('usuariosEmptyState').classList.add('hidden');

  const params = new URLSearchParams({ page: String(pagina), size: String(size) });
  if (buscar) params.append('buscar', buscar);
  if (estado) params.append('estado', estado);
  if (rol)    params.append('rol', rol);

  actualizarSubtituloFiltros(buscar, estado, rol);
  resaltarTarjetaActiva(estado);

  try {
    const res  = await fetch(`${API_USUARIOS}?${params.toString()}`);
    const data = await res.json();

    if (!res.ok) {
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje ?? 'Error al consultar usuarios.'}`, 'error');
      mostrarSpinnerUsuarios(false);
      return;
    }

    // Actualizar tarjetas de resumen
    if (data.resumen) {
      document.getElementById('statTotalUsuarios').textContent     = data.resumen.totalUsuarios ?? 0;
      document.getElementById('statUsuariosActivos').textContent   = data.resumen.activos ?? 0;
      document.getElementById('statUsuariosInactivos').textContent = data.resumen.inactivos ?? 0;
    }

    usuariosTotalPaginas   = data.totalPaginas   ?? 1;
    usuariosTotalRegistros = data.totalRegistros ?? 0;
    usuariosCache          = data.datos          ?? [];

    if (usuariosCache.length === 0) {
      mostrarSpinnerUsuarios(false);
      document.getElementById('usuariosEmptyState').classList.remove('hidden');
      renderPaginacionUsuarios();
      document.getElementById('usuariosPagination').style.display = 'flex';
      return;
    }

    renderTablaUsuarios(usuariosCache);
    renderPaginacionUsuarios();

    mostrarSpinnerUsuarios(false);
    document.getElementById('usuariosTableWrap').style.display = 'block';
    document.getElementById('usuariosPagination').style.display = 'flex';

  } catch (err) {
    console.error('Error al cargar usuarios:', err);
    mostrarSpinnerUsuarios(false);
    mostrarToast('No se pudo conectar con la API de usuarios. Verifique que Spring Boot y MySQL (XAMPP) estén activos.', 'error');
    document.getElementById('usuariosEmptyState').classList.remove('hidden');
  }
}

function buscarUsuarios() {
  cargarUsuarios(0);
}

function filtrarPorTarjetaEstado(estado) {
  document.getElementById('usuarioFiltroEstado').value = estado;
  cargarUsuarios(0);
}

function limpiarFiltrosUsuarios() {
  document.getElementById('usuarioBuscar').value = '';
  document.getElementById('usuarioFiltroEstado').value = '';
  document.getElementById('usuarioFiltroRol').value = '';
  cargarUsuarios(0);
}

function actualizarSubtituloFiltros(buscar, estado, rol) {
  const el = document.getElementById('usuariosFiltroResumen');
  const partes = [];
  if (buscar) partes.push(`Búsqueda: "${buscar}"`);
  if (rol)    partes.push(`Rol: ${rol}`);
  if (estado) partes.push(`Estado: ${estado}`);
  el.textContent = partes.length > 0
    ? `Filtros activos — ${partes.join(' · ')}`
    : 'Mostrando todos los usuarios registrados';
}

function resaltarTarjetaActiva(estado) {
  document.querySelector('.stat-total')?.classList.toggle('stat-selected', estado === '');
  document.querySelector('.stat-active')?.classList.toggle('stat-selected', estado === 'ACTIVO');
  document.querySelector('.stat-inactive')?.classList.toggle('stat-selected', estado === 'INACTIVO');
}

// ════════════════════════════════════════════════════════════════════════
// VER DETALLE POR ID (GET /{id})
// ════════════════════════════════════════════════════════════════════════
async function verDetalleUsuario(id) {
  try {
    const res  = await fetch(`${API_USUARIOS}/${id}`);
    const data = await res.json();

    if (!res.ok) {
      cerrarDetalleUsuario();
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje}`, 'error');
      return;
    }

    mostrarDetalleUsuario(data.datos);
  } catch (err) {
    console.error('Error al consultar detalle del usuario:', err);
    mostrarToast('Error de conexión al consultar el usuario.', 'error');
  }
}

function mostrarDetalleUsuario(u) {
  usuarioDetalleId = u.id;
  usuarioDetalleActual = u;
  const panel = document.getElementById('usuarioDetailPanel');
  const esActivo = String(u.estado || '').toUpperCase() === 'ACTIVO';

  const btnToggle = document.getElementById('btnToggleEstadoDetalle');
  if (btnToggle) {
    if (esActivo) {
      btnToggle.className = 'btn btn-danger btn-sm';
      btnToggle.innerHTML = `${ICON_BAN}<span>Desactivar</span>`;
    } else {
      btnToggle.className = 'btn btn-success btn-sm';
      btnToggle.innerHTML = `${ICON_CHECK}<span>Activar</span>`;
    }
  }

  const campos = [
    { label: 'ID',                 valor: `#${u.id}` },
    { label: 'Nombre de Usuario',  valor: `@${u.username}` },
    { label: 'Nombres',            valor: u.nombres },
    { label: 'Apellidos',          valor: u.apellidos },
    { label: 'Correo Electrónico', valor: u.correo },
    { label: 'Rol',                valor: u.rol },
    { label: 'Estado',             valor: esActivo ? '● ACTIVO' : '○ INACTIVO' }
  ];

  document.getElementById('usuarioDetailContent').innerHTML = `
    <div class="detail-grid">
      ${campos.map(c => `
        <div class="detail-item">
          <div class="detail-item-label">${c.label}</div>
          <div class="detail-item-value">${escHtml(c.valor ?? '—')}</div>
        </div>
      `).join('')}
    </div>
  `;

  panel.classList.remove('hidden');
  panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

function cerrarDetalleUsuario() {
  usuarioDetalleId = null;
  usuarioDetalleActual = null;
  document.getElementById('usuarioDetailPanel').classList.add('hidden');
}

function editarUsuarioDesdeDetalle() {
  if (usuarioDetalleId) {
    abrirModalEditarUsuario(usuarioDetalleId);
  }
}

function toggleEstadoDesdeDetalle() {
  if (!usuarioDetalleId) return;
  const esActivo = String(usuarioDetalleActual?.estado || '').toUpperCase() === 'ACTIVO';
  if (esActivo) {
    confirmarAccionEliminarUsuario(usuarioDetalleId, false);
  } else {
    reactivarUsuario(usuarioDetalleId);
  }
}

// ════════════════════════════════════════════════════════════════════════
// MODAL REGISTRAR / EDITAR USUARIO (POST / PUT)
// ════════════════════════════════════════════════════════════════════════
function abrirModalCrearUsuario() {
  document.getElementById('uFormId').value = '';
  document.getElementById('usuarioModalTitle').textContent = 'Registrar Usuario';
  document.getElementById('usuarioForm').reset();
  document.getElementById('uFormRol').value = 'Titular';
  document.getElementById('uFormEstado').value = 'ACTIVO';

  const passInput = document.getElementById('uFormPassword');
  passInput.type = 'password';
  passInput.required = true;
  passInput.placeholder = 'Mínimo 4 caracteres';
  document.getElementById('uPasswordReqMark').classList.remove('hidden');
  document.getElementById('uPasswordHint').classList.add('hidden');

  document.getElementById('usuarioFormModalOverlay').classList.remove('hidden');
  document.getElementById('uFormUsername').focus();
}

async function abrirModalEditarUsuario(id) {
  try {
    const res  = await fetch(`${API_USUARIOS}/${id}`);
    const data = await res.json();

    if (!res.ok) {
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje}`, 'error');
      return;
    }

    const u = data.datos;
    document.getElementById('uFormId').value = u.id;
    document.getElementById('usuarioModalTitle').textContent = `Editar Usuario (ID #${u.id})`;
    document.getElementById('uFormUsername').value  = u.username  || '';
    document.getElementById('uFormPassword').value  = '';
    document.getElementById('uFormNombres').value   = u.nombres   || '';
    document.getElementById('uFormApellidos').value = u.apellidos || '';
    document.getElementById('uFormCorreo').value    = u.correo    || '';
    document.getElementById('uFormRol').value       = u.rol       || 'Titular';
    document.getElementById('uFormEstado').value    = u.estado    || 'ACTIVO';

    const passInput = document.getElementById('uFormPassword');
    passInput.type = 'password';
    passInput.required = false;
    passInput.placeholder = 'Nueva contraseña (opcional)';
    document.getElementById('uPasswordReqMark').classList.add('hidden');
    document.getElementById('uPasswordHint').classList.remove('hidden');

    document.getElementById('usuarioFormModalOverlay').classList.remove('hidden');
    document.getElementById('uFormUsername').focus();
  } catch (err) {
    console.error('Error al obtener datos del usuario:', err);
    mostrarToast('No se pudieron cargar los datos del usuario.', 'error');
  }
}

function cerrarModalUsuario() {
  document.getElementById('usuarioFormModalOverlay').classList.add('hidden');
}

function togglePasswordVisibility() {
  const input = document.getElementById('uFormPassword');
  input.type = input.type === 'password' ? 'text' : 'password';
}

async function guardarUsuario(event) {
  event.preventDefault();

  const id        = document.getElementById('uFormId').value.trim();
  const username  = document.getElementById('uFormUsername').value.trim();
  const password  = document.getElementById('uFormPassword').value;
  const nombres   = document.getElementById('uFormNombres').value.trim();
  const apellidos = document.getElementById('uFormApellidos').value.trim();
  const correo    = document.getElementById('uFormCorreo').value.trim();
  const rol       = document.getElementById('uFormRol').value;
  const estado    = document.getElementById('uFormEstado').value;

  const esEdicion = Boolean(id);

  if (!username || !nombres || !apellidos || !correo) {
    mostrarToast('Complete todos los campos obligatorios.', 'error');
    return;
  }
  if (!esEdicion && (!password || password.trim().length < 4)) {
    mostrarToast('La contraseña es obligatoria y debe tener al menos 4 caracteres.', 'error');
    return;
  }

  const payload = { username, nombres, apellidos, correo, rol, estado };
  if (password && password.trim().length > 0) {
    payload.password = password;
  }

  const url    = esEdicion ? `${API_USUARIOS}/${id}` : API_USUARIOS;
  const metodo = esEdicion ? 'PUT' : 'POST';
  const btn    = document.getElementById('btnGuardarUsuario');
  const btnDefaultHtml = `${ICON_CHECK}<span>Guardar Usuario</span>`;

  try {
    btn.disabled = true;
    btn.textContent = 'Guardando…';

    const res  = await fetch(url, {
      method: metodo,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();

    btn.disabled = false;
    btn.innerHTML = btnDefaultHtml;

    if (!res.ok) {
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje}`, 'error');
      return;
    }

    cerrarModalUsuario();
    mostrarToast(data.mensaje || (esEdicion ? 'Usuario actualizado correctamente.' : 'Usuario registrado correctamente.'), 'success');

    await cargarUsuarios(esEdicion ? usuariosPaginaActual : 0);

    if (esEdicion && usuarioDetalleId === Number(id) && data.datos) {
      mostrarDetalleUsuario(data.datos);
    }
  } catch (err) {
    console.error('Error al guardar usuario:', err);
    btn.disabled = false;
    btn.innerHTML = btnDefaultHtml;
    mostrarToast('Error de conexión al guardar el usuario.', 'error');
  }
}

// ════════════════════════════════════════════════════════════════════════
// REACTIVAR USUARIO (PUT)
// ════════════════════════════════════════════════════════════════════════
async function reactivarUsuario(id) {
  const usuario = usuariosCache.find(u => u.id === id) || (usuarioDetalleActual?.id === id ? usuarioDetalleActual : null);
  if (!usuario) return;

  try {
    const res = await fetch(`${API_USUARIOS}/${id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        username: usuario.username,
        nombres: usuario.nombres,
        apellidos: usuario.apellidos,
        correo: usuario.correo,
        rol: usuario.rol,
        estado: 'ACTIVO'
      })
    });
    const data = await res.json();
    if (!res.ok) {
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje}`, 'error');
      return;
    }
    mostrarToast(`Usuario "${usuario.username}" reactivado correctamente.`, 'success');
    await cargarUsuarios(usuariosPaginaActual);
    if (usuarioDetalleId === id && data.datos) {
      mostrarDetalleUsuario(data.datos);
    }
  } catch (err) {
    console.error('Error al reactivar usuario:', err);
    mostrarToast('Error de conexión al reactivar el usuario.', 'error');
  }
}

// ════════════════════════════════════════════════════════════════════════
// DESACTIVAR O ELIMINAR USUARIO (DELETE)
// ════════════════════════════════════════════════════════════════════════
function confirmarAccionEliminarUsuario(id, fisico = false) {
  const u = usuariosCache.find(item => item.id === id) || (usuarioDetalleActual?.id === id ? usuarioDetalleActual : null);
  const etiqueta = u ? `<strong>${escHtml(u.nombres)} ${escHtml(u.apellidos)}</strong> (@${escHtml(u.username)})` : `<strong>ID #${id}</strong>`;

  usuarioPendienteAccion = { id, fisico };

  const titleEl = document.getElementById('uConfirmTitle');
  const bodyEl  = document.getElementById('uConfirmBody');
  const btnEl   = document.getElementById('uConfirmBtn');
  const iconEl  = document.getElementById('uConfirmIcon');

  if (fisico) {
    iconEl.innerHTML = '&#9888;';
    iconEl.className = 'modal-icon';
    titleEl.textContent = 'Eliminar usuario permanentemente';
    bodyEl.innerHTML = `¿Está seguro de eliminar de forma permanente a ${etiqueta}?<br/><span style="color:#ff7a7a">Esta acción eliminará el registro de MySQL y no se puede deshacer.</span>`;
    btnEl.textContent = 'Eliminar permanentemente';
  } else {
    iconEl.innerHTML = '&#9888;';
    iconEl.className = 'modal-icon modal-icon-gold';
    titleEl.textContent = 'Desactivar usuario';
    bodyEl.innerHTML = `¿Desea desactivar al usuario ${etiqueta}?<br/>Su estado cambiará a <strong>INACTIVO</strong> y podrá reactivarlo cuando lo necesite.`;
    btnEl.textContent = 'Desactivar usuario';
  }

  document.getElementById('usuarioConfirmOverlay').classList.remove('hidden');
}

function cerrarConfirmUsuario() {
  usuarioPendienteAccion = null;
  document.getElementById('usuarioConfirmOverlay').classList.add('hidden');
}

async function ejecutarEliminarODesactivarUsuario() {
  if (!usuarioPendienteAccion) return;
  const { id, fisico } = usuarioPendienteAccion;
  cerrarConfirmUsuario();

  try {
    const res  = await fetch(`${API_USUARIOS}/${id}?fisico=${fisico}`, { method: 'DELETE' });
    const data = await res.json();

    if (!res.ok) {
      mostrarToast(`Error ${data.codigo ?? res.status}: ${data.mensaje}`, 'error');
      return;
    }

    mostrarToast(data.mensaje || 'Operación realizada correctamente.', 'success');

    if (usuarioDetalleId === id) {
      if (fisico) {
        cerrarDetalleUsuario();
      } else {
        verDetalleUsuario(id);
      }
    }

    await cargarUsuarios(usuariosPaginaActual);
  } catch (err) {
    console.error('Error al eliminar/desactivar usuario:', err);
    mostrarToast('Error de conexión al procesar la solicitud.', 'error');
  }
}

// ════════════════════════════════════════════════════════════════════════
// RENDERIZAR TABLA DE USUARIOS
// ════════════════════════════════════════════════════════════════════════
function renderTablaUsuarios(usuarios) {
  const tbody = document.getElementById('usuariosTableBody');
  tbody.innerHTML = '';

  usuarios.forEach(u => {
    const esActivo = String(u.estado || '').toUpperCase() === 'ACTIVO';
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td class="col-id"><strong style="color:var(--gold-light)">#${u.id}</strong></td>
      <td class="col-username" title="@${escHtml(u.username)}"><span class="username-tag">@${escHtml(u.username)}</span></td>
      <td class="col-nombres" title="${escHtml(u.nombres)}">${escHtml(u.nombres)}</td>
      <td class="col-apellidos" title="${escHtml(u.apellidos)}">${escHtml(u.apellidos)}</td>
      <td class="col-correo" title="${escHtml(u.correo)}">${escHtml(u.correo)}</td>
      <td class="col-rol"><span class="badge ${claseRol(u.rol)}">${escHtml(u.rol)}</span></td>
      <td class="col-estado">
        <span class="badge ${esActivo ? 'badge-active' : 'badge-inactive'}">
          ${esActivo ? '● ACTIVO' : '○ INACTIVO'}
        </span>
      </td>
      <td class="actions-td">
        <div class="actions-cell">
          <button type="button" class="btn-action btn-icon-view" onclick="verDetalleUsuario(${u.id})" title="Ver detalle">
            ${ICON_EYE}<span>Ver</span>
          </button>
          <button type="button" class="btn-action btn-icon-edit" onclick="abrirModalEditarUsuario(${u.id})" title="Editar usuario">
            ${ICON_EDIT}<span>Editar</span>
          </button>
          ${esActivo
            ? `<button type="button" class="btn-action btn-icon-toggle" onclick="confirmarAccionEliminarUsuario(${u.id}, false)" title="Desactivar usuario">${ICON_BAN}<span>Desactivar</span></button>`
            : `<button type="button" class="btn-action btn-icon-activate" onclick="reactivarUsuario(${u.id})" title="Reactivar usuario">${ICON_CHECK}<span>Activar</span></button>`
          }
          <button type="button" class="btn-action btn-icon-delete btn-icon-only" onclick="confirmarAccionEliminarUsuario(${u.id}, true)" title="Eliminar permanentemente" aria-label="Eliminar permanentemente">
            ${ICON_TRASH}
          </button>
        </div>
      </td>
    `;
    tbody.appendChild(tr);
  });
}

function claseRol(rol) {
  const r = String(rol || '').toLowerCase();
  if (r.includes('super') || r.includes('admin')) return 'badge-role-super';
  if (r.includes('funcionario')) return 'badge-role-func';
  return 'badge-role-titular';
}

// ════════════════════════════════════════════════════════════════════════
// PAGINACIÓN DE USUARIOS
// ════════════════════════════════════════════════════════════════════════
function renderPaginacionUsuarios() {
  const size   = Number(document.getElementById('usuariosPageSize').value);
  const inicio = usuariosTotalRegistros === 0 ? 0 : usuariosPaginaActual * size + 1;
  const fin    = Math.min(inicio + size - 1, usuariosTotalRegistros);

  document.getElementById('usuariosPagInfo').textContent =
    usuariosTotalRegistros === 0
      ? 'Sin usuarios registrados'
      : `Mostrando ${inicio}–${fin} de ${usuariosTotalRegistros} usuarios · Página ${usuariosPaginaActual + 1} de ${usuariosTotalPaginas}`;

  document.getElementById('uBtnPrimera').disabled   = usuariosPaginaActual === 0;
  document.getElementById('uBtnAnterior').disabled  = usuariosPaginaActual === 0;
  document.getElementById('uBtnSiguiente').disabled = usuariosPaginaActual >= usuariosTotalPaginas - 1;
  document.getElementById('uBtnUltima').disabled    = usuariosPaginaActual >= usuariosTotalPaginas - 1;

  const contenedor = document.getElementById('usuariosPaginasBotones');
  contenedor.innerHTML = '';
  const rango    = 2;
  const inicioP  = Math.max(0, usuariosPaginaActual - rango);
  const finP     = Math.min(usuariosTotalPaginas - 1, usuariosPaginaActual + rango);

  if (inicioP > 0) {
    agregarBotonPaginaUsuarios(contenedor, 0);
    if (inicioP > 1) contenedor.appendChild(crearEllipsisUsuarios());
  }
  for (let i = inicioP; i <= finP; i++) {
    agregarBotonPaginaUsuarios(contenedor, i);
  }
  if (finP < usuariosTotalPaginas - 1) {
    if (finP < usuariosTotalPaginas - 2) contenedor.appendChild(crearEllipsisUsuarios());
    agregarBotonPaginaUsuarios(contenedor, usuariosTotalPaginas - 1);
  }
}

function agregarBotonPaginaUsuarios(contenedor, num) {
  const btn = document.createElement('button');
  btn.type = 'button';
  btn.className = 'btn-pag-num' + (num === usuariosPaginaActual ? ' active' : '');
  btn.textContent = num + 1;
  btn.onclick = () => irAPaginaUsuarios(num);
  contenedor.appendChild(btn);
}

function crearEllipsisUsuarios() {
  const span = document.createElement('span');
  span.textContent = '…';
  span.style.cssText = 'color:var(--text-3);padding:0 4px;line-height:30px;';
  return span;
}

function irAPaginaUsuarios(num) {
  if (num < 0 || num >= usuariosTotalPaginas) return;
  cargarUsuarios(num);
}

function cambiarTamanoUsuarios() {
  cargarUsuarios(0);
}

// ════════════════════════════════════════════════════════════════════════
// HELPERS
// ════════════════════════════════════════════════════════════════════════
function mostrarSpinnerUsuarios(visible) {
  document.getElementById('usuariosSpinner').style.display = visible ? 'flex' : 'none';
}

function escHtml(str) {
  if (str == null) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}
