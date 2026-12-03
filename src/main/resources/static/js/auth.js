import {
    api,
    ApiError,
    clearSession,
    getSession,
    HOME_POR_ROL,
    saveSession,
} from './api.js';

const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => document.querySelectorAll(selector);

const PENDING_KEY = 'tn.pendingActivation';
const aviso = $('#aviso');

let pendingActivation = null;
let cooldownTimer = null;

function mostrarAviso(mensaje, tipo = 'error') {
    aviso.textContent = mensaje;
    aviso.className = `aviso aviso--${tipo}`;
    aviso.hidden = false;
}

function ocultarAviso() {
    aviso.hidden = true;
    aviso.textContent = '';
}

function mensajeDe(error) {
    if (error instanceof ApiError) return error.message;
    console.error(error);
    return 'Ha ocurrido un error inesperado.';
}

// Los paneles de recuperación y reseteo no tienen pestaña propia:
// mantienen activa la pestaña de login.
function mostrarPanel(nombre) {
    const pestañaActiva = (nombre === 'recuperar' || nombre === 'reset') ? 'login' : nombre;

    $$('.tab').forEach((tab) => {
        const activo = tab.dataset.panel === pestañaActiva;
        tab.classList.toggle('is-active', activo);
        tab.setAttribute('aria-selected', String(activo));
    });
    $$('.panel').forEach((panel) => {
        panel.classList.toggle('is-active', panel.dataset.panel === nombre);
    });
    ocultarAviso();

    const primerCampo = document.querySelector('.panel.is-active input:not([disabled])');
    if (primerCampo) primerCampo.focus();
}

function pintarSesion() {
    const sesion = getSession();
    const banner = $('#banner-sesion');
    banner.hidden = !sesion;
    if (!sesion) return;
    banner.querySelector('[data-usuario]').textContent = sesion.username || '—';
    banner.querySelector('[data-rol]').textContent = sesion.rol || '—';
    $('#btn-panel').href = HOME_POR_ROL[sesion.rol] ?? 'index.html';
}

/* ---------- estado pendiente de activación ---------- */

function leerPendiente() {
    try {
        const raw = sessionStorage.getItem(PENDING_KEY);
        if (!raw) return null;
        const datos = JSON.parse(raw);
        if (!datos || !datos.username || !datos.email) return null;
        return datos;
    } catch {
        return null;
    }
}

function guardarPendiente(username, email) {
    pendingActivation = {
        username: String(username || '').trim(),
        email: String(email || '').trim().toLowerCase(),
    };
    sessionStorage.setItem(PENDING_KEY, JSON.stringify(pendingActivation));
    pintarPendiente();
}

function limpiarPendiente() {
    pendingActivation = null;
    sessionStorage.removeItem(PENDING_KEY);
}

function pintarPendiente() {
    if (!pendingActivation) return;
    $('#act-username').value = pendingActivation.username;
    $('#act-email').value = pendingActivation.email;
}

/* ---------- cooldown del reenvío ---------- */

function iniciarCooldown(segundos = 60) {
    clearInterval(cooldownTimer);
    const boton = $('#btn-reenviar');
    let restante = segundos;

    const actualizar = () => {
        if (restante > 0) {
            boton.disabled = true;
            boton.textContent = `Reenviar en ${restante} s`;
            restante -= 1;
        } else {
            clearInterval(cooldownTimer);
            boton.disabled = false;
            boton.textContent = 'Reenviar código';
        }
    };

    actualizar();
    cooldownTimer = setInterval(actualizar, 1000);
}

/* ---------- navegación ---------- */

$$('.tab').forEach((tab) => {
    tab.addEventListener('click', () => mostrarPanel(tab.dataset.panel));
});

$('#btn-olvido').addEventListener('click', () => mostrarPanel('recuperar'));
$('#btn-volver-login').addEventListener('click', () => mostrarPanel('login'));
$('#btn-reset-login').addEventListener('click', () => mostrarPanel('login'));

$('#btn-tengo-codigo').addEventListener('click', () => {
    const username = $('#act-username').value.trim() || $('#login-username').value.trim();
    if (username) $('#reset-username').value = username;
    mostrarPanel('reset');
});

$('#btn-salir').addEventListener('click', () => {
    clearSession();
    pintarSesion();
    mostrarPanel('login');
    mostrarAviso('Sesión cerrada.', 'ok');
});

$('#reg-dni').addEventListener('input', (event) => {
    event.target.value = event.target.value.toUpperCase();
});

/* ---------- login ---------- */

$('#form-login').addEventListener('submit', async (event) => {
    event.preventDefault();
    const formulario = event.currentTarget;
    if (!formulario.reportValidity()) return;

    const boton = formulario.querySelector('button[type="submit"]');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Entrando…';
    ocultarAviso();

    try {
        const datos = new FormData(formulario);
        const sesion = await api.login(datos.get('username').trim(), datos.get('password'));
        saveSession(sesion);
        pintarSesion();
        mostrarAviso(`Bienvenido, ${sesion.username}. Abriendo tu panel…`, 'ok');
        window.location.href = HOME_POR_ROL[sesion.rol] ?? 'index.html';
    } catch (error) {
        const mensaje = mensajeDe(error);
        mostrarAviso(
            error instanceof ApiError && error.status === 401
                ? `${mensaje} Si la cuenta aún no está activada, usa la pestaña “Activar cuenta”.`
                : mensaje
        );
        boton.disabled = false;
        boton.textContent = textoOriginal;
    }
});

/* ---------- registro ---------- */

$('#form-registro').addEventListener('submit', async (event) => {
    event.preventDefault();
    const formulario = event.currentTarget;
    if (!formulario.reportValidity()) return;

    const boton = formulario.querySelector('button[type="submit"]');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Creando cuenta…';
    ocultarAviso();

    try {
        const datos = Object.fromEntries(new FormData(formulario));
        datos.dni = datos.dni.trim().toUpperCase();
        datos.email = datos.email.trim().toLowerCase();

        const creado = await api.registrarCliente(datos);
        const username = creado.username;
        const email = datos.email;

        guardarPendiente(username, email);
        $('#act-username').value = username;
        $('#act-email').value = email;
        $('#reset-username').value = username;

        mostrarPanel('activar');
        mostrarAviso(
            `Cuenta creada. Te hemos enviado un código de activación a ${email}. ` +
            'Revisa tu correo y escríbelo aquí para activar la cuenta.',
            'ok'
        );
        formulario.reset();
        $('#act-code').focus();
    } catch (error) {
        mostrarAviso(mensajeDe(error));
    } finally {
        boton.disabled = false;
        boton.textContent = textoOriginal;
    }
});

/* ---------- activación ---------- */

$('#form-activar').addEventListener('submit', async (event) => {
    event.preventDefault();
    const formulario = event.currentTarget;
    if (!formulario.reportValidity()) return;

    const datos = new FormData(formulario);
    const username = datos.get('username').trim();
    const code = datos.get('code').trim();
    const newPassword = datos.get('newPassword');

    if (!username) {
        mostrarAviso('Indica el usuario de la cuenta.', 'error');
        return;
    }

    const boton = formulario.querySelector('button[type="submit"]');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Activando…';
    ocultarAviso();

    try {
        const sesion = await api.activarCuenta({ username, code, newPassword });
        limpiarPendiente();
        saveSession(sesion);
        pintarSesion();
        mostrarAviso('Cuenta activada. Abriendo tu panel…', 'ok');
        window.location.href = HOME_POR_ROL[sesion.rol] ?? 'index.html';
    } catch (error) {
        mostrarAviso(mensajeDe(error));
        boton.disabled = false;
        boton.textContent = textoOriginal;
    }
});

$('#btn-reenviar').addEventListener('click', async () => {
    const emailInput = $('#act-email');
    const email = (emailInput.value || pendingActivation?.email || '').trim().toLowerCase();

    if (!email || !emailInput.checkValidity()) {
        emailInput.reportValidity();
        mostrarAviso('Indica un email válido para reenviar el código.', 'error');
        return;
    }

    const boton = $('#btn-reenviar');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Enviando…';
    ocultarAviso();

    try {
        await api.forgotPassword(email);
        mostrarAviso(
            'Si la cuenta está pendiente, se ha generado un nuevo código. ' +
            'Revisa el correo o la consola de desarrollo. El código anterior deja de ser válido.',
            'ok'
        );
        iniciarCooldown(60);
    } catch (error) {
        if (error instanceof ApiError && error.status === 429) {
            mostrarAviso(
                'Demasiadas solicitudes. Espera un minuto antes de volver a pedir el código.',
                'error'
            );
            iniciarCooldown(60);
        } else {
            mostrarAviso(mensajeDe(error));
            boton.disabled = false;
            boton.textContent = textoOriginal;
        }
    }
});

$('#btn-ir-login').addEventListener('click', () => {
    const username = $('#act-username').value.trim();
    if (username) $('#login-username').value = username;
    mostrarPanel('login');
    $('#login-password').focus();
});

/* ---------- recuperación y reseteo ---------- */

$('#form-recuperar').addEventListener('submit', async (event) => {
    event.preventDefault();
    const formulario = event.currentTarget;
    if (!formulario.reportValidity()) return;

    const boton = formulario.querySelector('button[type="submit"]');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Enviando…';
    ocultarAviso();

    try {
        const datos = new FormData(formulario);
        await api.forgotPassword(datos.get('email').trim().toLowerCase());
        const username = $('#login-username').value.trim() || $('#act-username').value.trim();
        if (username) $('#reset-username').value = username;
        mostrarPanel('reset');
        mostrarAviso(
            'Si el email está registrado, recibirás un código. ' +
            'Introduce el usuario, el código y la nueva contraseña. ' +
            'Si la cuenta aún no está activada, usa la pestaña “Activar cuenta”.',
            'ok'
        );
        $('#reset-username').focus();
    } catch (error) {
        mostrarAviso(mensajeDe(error));
    } finally {
        boton.disabled = false;
        boton.textContent = textoOriginal;
    }
});

$('#form-reset').addEventListener('submit', async (event) => {
    event.preventDefault();
    const formulario = event.currentTarget;
    if (!formulario.reportValidity()) return;

    const boton = formulario.querySelector('button[type="submit"]');
    const textoOriginal = boton.textContent;
    boton.disabled = true;
    boton.textContent = 'Restableciendo…';
    ocultarAviso();

    try {
        const datos = new FormData(formulario);
        const username = datos.get('username').trim();
        await api.resetPassword({
            username,
            code: datos.get('code').trim(),
            newPassword: datos.get('newPassword'),
        });
        $('#login-username').value = username;
        mostrarPanel('login');
        mostrarAviso('Contraseña restablecida. Entra con la nueva contraseña.', 'ok');
        $('#login-password').focus();
    } catch (error) {
        mostrarAviso(mensajeDe(error));
        boton.disabled = false;
        boton.textContent = textoOriginal;
    }
});

/* ---------- inicialización ---------- */

pendingActivation = leerPendiente();
pintarPendiente();
pintarSesion();

const motivo = new URLSearchParams(window.location.search).get('sesion');
if (motivo === 'expirada') {
    mostrarAviso('Tu sesión ha caducado. Vuelve a entrar.', 'error');
}
if (motivo === 'cambiada') {
    mostrarAviso('Contraseña cambiada. Entra con la nueva.', 'ok');
}
if (motivo) {
    window.history.replaceState(null, '', 'index.html');
}
