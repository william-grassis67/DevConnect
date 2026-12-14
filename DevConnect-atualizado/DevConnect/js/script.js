'use strict';

const form = document.getElementById('login-form');
const email = document.getElementById('email');
const password = document.getElementById('password');
const remember = document.getElementById('remember');
const toggle = document.getElementById('toggle');
const statusBox = document.getElementById('status');
const button = form.querySelector('.submit');
const EMAIL_KEY = 'devconnect:email';
const { endpoints } = window.DEVCONNECT;

const emailRule = (value) => !value.trim()
  ? 'Informe seu email.'
  : /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim()) ? '' : 'Use um email válido.';

function validate(input) {
  const message = input === email
    ? emailRule(input.value)
    : input.value ? '' : 'Informe sua senha.';
  document.getElementById(`${input.id}-error`).textContent = message;
  input.setAttribute('aria-invalid', String(Boolean(message)));
  return !message;
}

[email, password].forEach((input) => {
  input.addEventListener('blur', () => input.value && validate(input));
  input.addEventListener('input', () => {
    statusBox.textContent = '';
    if (input.getAttribute('aria-invalid') === 'true') validate(input);
  });
});

toggle.addEventListener('click', () => {
  const show = password.type === 'password';
  password.type = show ? 'text' : 'password';
  toggle.textContent = show ? 'Ocultar' : 'Mostrar';
  toggle.setAttribute('aria-pressed', String(show));
});

try {
  const savedEmail = localStorage.getItem(EMAIL_KEY);
  if (savedEmail) {
    email.value = savedEmail;
    remember.checked = true;
  }
} catch {
  // Login continua disponível caso o armazenamento de email esteja bloqueado.
}

if (new URLSearchParams(location.search).has('cadastro')) {
  statusBox.textContent = 'Conta criada. Entre com seus dados.';
}

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  const invalid = [email, password].filter((input) => !validate(input));
  if (invalid.length) return invalid[0].focus();

  button.disabled = true;
  statusBox.textContent = 'Entrando…';
  try {
    const data = await Api.post(endpoints.login, {
      email: email.value.trim(),
      password: password.value
    });
    if (typeof data?.accessToken !== 'string' || !data.accessToken || data.tokenType !== 'Bearer') {
      throw new Error('O servidor retornou uma resposta de autenticação inválida.');
    }

    Api.session.set(data.accessToken, remember.checked);
    try {
      if (remember.checked) localStorage.setItem(EMAIL_KEY, email.value.trim());
      else localStorage.removeItem(EMAIL_KEY);
    } catch {
      // A sessão fica disponível nesta aba mesmo sem lembrar o email.
    }
    location.assign('../feed/index.html');
  } catch (error) {
    statusBox.textContent = error.message;
    button.disabled = false;
  }
});

document.querySelectorAll('[data-soon]').forEach((link) => {
  link.addEventListener('click', (event) => {
    event.preventDefault();
    statusBox.textContent = `${link.dataset.soon} ainda não está disponível.`;
  });
});
