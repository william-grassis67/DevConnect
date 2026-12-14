'use strict';

const form = document.getElementById('register-form');
const statusBox = document.getElementById('status');
const button = form.querySelector('.submit');
const fields = [
  { name: 'nome', label: 'Nome', type: 'text', autocomplete: 'name', maxLength: 100 },
  { name: 'nickname', label: 'Nome de usuário', type: 'text', autocomplete: 'username', minLength: 3, maxLength: 30, pattern: '[A-Za-z0-9._\\-]+' },
  { name: 'email', label: 'Email', type: 'email', autocomplete: 'email', maxLength: 254 },
  { name: 'senha', label: 'Senha', type: 'password', autocomplete: 'new-password', minLength: 8, maxLength: 72 }
];

fields.forEach((field) => {
  const box = document.createElement('div');
  box.className = 'field';
  const label = Object.assign(document.createElement('label'), {
    htmlFor: field.name,
    textContent: field.label
  });
  const input = Object.assign(document.createElement('input'), {
    id: field.name,
    name: field.name,
    type: field.type,
    required: true,
    autocomplete: field.autocomplete
  });
  if (field.minLength) input.minLength = field.minLength;
  if (field.maxLength) input.maxLength = field.maxLength;
  if (field.pattern) input.pattern = field.pattern;
  input.setAttribute('aria-describedby', `${field.name}-error`);
  const error = Object.assign(document.createElement('p'), {
    id: `${field.name}-error`,
    className: 'error'
  });
  error.setAttribute('aria-live', 'polite');
  input.addEventListener('input', () => {
    error.textContent = '';
    input.removeAttribute('aria-invalid');
  });
  box.append(label, input, error);
  document.getElementById('fields').append(box);
});

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  let firstInvalid;

  fields.forEach(({ name }) => {
    const input = form.elements.namedItem(name);
    const error = document.getElementById(`${name}-error`);
    const valid = input.value.trim() !== '' && input.validity.valid;
    error.textContent = valid
      ? ''
      : input.value.trim() === ''
        ? 'Preencha este campo.'
        : name === 'nickname'
          ? 'Use 3 a 30 caracteres: letras, números, ponto, hífen ou sublinhado.'
          : name === 'senha'
            ? 'A senha deve ter entre 8 e 72 caracteres.'
            : input.validationMessage;
    input.setAttribute('aria-invalid', String(!valid));
    if (!valid) firstInvalid ||= input;
  });

  if (firstInvalid) return firstInvalid.focus();

  button.disabled = true;
  statusBox.textContent = 'Criando conta…';
  try {
    const registration = Object.fromEntries(new FormData(form));
    await Api.post(window.DEVCONNECT.endpoints.register, registration);
    location.assign('../login/index.html?cadastro=ok');
  } catch (error) {
    statusBox.textContent = error.message;
    button.disabled = false;
  }
});
