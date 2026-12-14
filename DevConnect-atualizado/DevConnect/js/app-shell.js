'use strict';

const shellScript = document.currentScript;
const appRoot = new URL('../', shellScript.src);
const page = document.body.dataset.page;
const gate = document.getElementById('auth-gate');
const appShell = document.getElementById('app-shell');
const pageContent = document.getElementById('page-content');
const pageLabels = {
  feed: 'Início',
  explore: 'Explorar',
  communities: 'Comunidades',
  messages: 'Mensagens',
  notifications: 'Notificações',
  profile: 'Meu perfil',
  settings: 'Configurações'
};
const navigation = [
  { id: 'feed', label: 'Início', icon: '⌂' },
  { id: 'explore', label: 'Explorar', icon: '⌕' },
  { id: 'communities', label: 'Comunidades', icon: '◈' },
  { id: 'messages', label: 'Mensagens', icon: '✉' },
  { id: 'notifications', label: 'Notificações', icon: '♡' },
  { id: 'profile', label: 'Meu perfil', icon: '◎' },
  { id: 'settings', label: 'Configurações', icon: '⚙' }
];
const mobileNavigationIds = new Set(['feed', 'explore', 'communities', 'messages', 'profile']);

function makeNavigationLink(item) {
  const link = document.createElement('a');
  link.className = 'nav-link';
  link.href = new URL(`${item.id}/index.html`, appRoot).href;
  link.dataset.pageLink = item.id;
  link.setAttribute('aria-label', item.label);
  if (item.id === page) {
    link.classList.add('active');
    link.setAttribute('aria-current', 'page');
  }

  const icon = document.createElement('span');
  icon.className = 'nav-icon';
  icon.setAttribute('aria-hidden', 'true');
  icon.textContent = item.icon;
  const label = document.createElement('span');
  label.className = 'nav-label';
  label.textContent = item.label;
  link.append(icon, label);
  return link;
}

function makeLogoutButton() {
  const button = document.createElement('button');
  button.className = 'nav-link logout-link';
  button.type = 'button';
  button.dataset.logout = '';
  button.setAttribute('aria-label', 'Sair');
  const icon = document.createElement('span');
  icon.className = 'nav-icon';
  icon.setAttribute('aria-hidden', 'true');
  icon.textContent = '↪';
  const label = document.createElement('span');
  label.className = 'nav-label';
  label.textContent = 'Sair';
  button.append(icon, label);
  return button;
}

function createShell() {
  const sidebar = document.createElement('aside');
  sidebar.className = 'sidebar';
  sidebar.setAttribute('aria-label', 'Navegação principal');

  const logo = document.createElement('a');
  logo.className = 'brand';
  logo.href = new URL('feed/index.html', appRoot).href;
  logo.setAttribute('aria-label', 'DevConnect, início');
  logo.append(document.createTextNode('Dev'));
  const logoAccent = document.createElement('span');
  logoAccent.textContent = 'Connect';
  logo.append(logoAccent);

  const desktopLinks = document.createElement('nav');
  desktopLinks.className = 'desktop-navigation';
  desktopLinks.setAttribute('aria-label', 'Seções');
  navigation.forEach((item) => desktopLinks.append(makeNavigationLink(item)));

  const account = document.createElement('div');
  account.className = 'sidebar-account';
  const avatar = document.createElement('span');
  avatar.className = 'avatar';
  avatar.dataset.userAvatar = '';
  avatar.setAttribute('aria-hidden', 'true');
  const accountText = document.createElement('span');
  accountText.className = 'account-copy';
  const accountName = document.createElement('strong');
  accountName.dataset.userName = '';
  accountName.textContent = 'Carregando…';
  const accountNickname = document.createElement('small');
  accountNickname.dataset.userNickname = '';
  accountText.append(accountName, accountNickname);
  account.append(avatar, accountText, makeLogoutButton());

  sidebar.append(logo, desktopLinks, account);

  const contentArea = document.createElement('div');
  contentArea.className = 'content-area';

  const topbar = document.createElement('header');
  topbar.className = 'topbar';
  const mobileBrand = logo.cloneNode(true);
  mobileBrand.className = 'brand mobile-brand';
  const currentPage = document.createElement('h2');
  currentPage.className = 'topbar-title';
  currentPage.textContent = pageLabels[page] || 'DevConnect';
  const userLink = document.createElement('a');
  userLink.className = 'topbar-profile';
  userLink.href = new URL('profile/index.html', appRoot).href;
  userLink.setAttribute('aria-label', 'Abrir meu perfil');
  const topAvatar = avatar.cloneNode(true);
  userLink.append(topAvatar);
  topbar.append(mobileBrand, currentPage, userLink);

  const mobileNavigation = document.createElement('nav');
  mobileNavigation.className = 'mobile-navigation';
  mobileNavigation.setAttribute('aria-label', 'Navegação móvel');
  navigation
    .filter((item) => mobileNavigationIds.has(item.id))
    .forEach((item) => mobileNavigation.append(makeNavigationLink(item)));

  const moreMenu = document.createElement('details');
  moreMenu.className = 'mobile-more';
  const moreSummary = document.createElement('summary');
  moreSummary.setAttribute('aria-label', 'Mais opções');
  const moreIcon = document.createElement('span');
  moreIcon.className = 'nav-icon';
  moreIcon.setAttribute('aria-hidden', 'true');
  moreIcon.textContent = '•••';
  const moreLabel = document.createElement('span');
  moreLabel.className = 'nav-label';
  moreLabel.textContent = 'Mais';
  moreSummary.append(moreIcon, moreLabel);
  const moreOptions = document.createElement('div');
  moreOptions.className = 'more-options';
  navigation
    .filter((item) => !mobileNavigationIds.has(item.id))
    .forEach((item) => moreOptions.append(makeNavigationLink(item)));
  moreOptions.append(makeLogoutButton());
  moreMenu.append(moreSummary, moreOptions);
  mobileNavigation.append(moreMenu);

  contentArea.append(topbar, pageContent, mobileNavigation);
  appShell.replaceChildren(sidebar, contentArea);
  gate.after(appShell);
  document.title = `${pageLabels[page] || 'DevConnect'} | DevConnect`;
}

function logout() {
  Api.session.clear();
  location.replace(new URL('login/index.html', appRoot).href);
}

function showUser(user) {
  window.DEVCONNECT_USER = user;
  const name = user.nome || user.nickname || 'Usuário';
  document.querySelectorAll('[data-user-name]').forEach((element) => {
    element.textContent = name;
  });
  document.querySelectorAll('[data-user-nickname]').forEach((element) => {
    element.textContent = user.nickname ? `@${user.nickname}` : '';
  });
  document.querySelectorAll('[data-user-avatar]').forEach((element) => {
    element.textContent = name.trim().charAt(0).toUpperCase();
    element.setAttribute('aria-label', `Perfil de ${name}`);
    element.replaceChildren(document.createTextNode(name.trim().charAt(0).toUpperCase()));
    if (user.avatarUrl) {
      const image = document.createElement('img');
      image.src = new URL(user.avatarUrl, window.DEVCONNECT.apiUrl).href;
      image.alt = '';
      image.addEventListener('load', () => {
        element.replaceChildren(image);
      });
    }
  });

  const profileName = document.getElementById('profile-name');
  if (profileName) profileName.textContent = name;
  const profileNickname = document.getElementById('profile-nickname');
  if (profileNickname) profileNickname.textContent = `@${user.nickname}`;
  const profileEmail = document.getElementById('profile-email');
  if (profileEmail) profileEmail.textContent = user.email;
  document.querySelectorAll('[data-user-email]').forEach((element) => {
    element.textContent = user.email || '';
  });
  gate.hidden = true;
  appShell.hidden = false;
  document.dispatchEvent(new CustomEvent('devconnect:authenticated', { detail: user }));
}

window.updateDevConnectUser = showUser;

async function authenticatePage() {
  gate.hidden = false;
  appShell.hidden = true;
  if (!Api.session.get()) {
    location.replace(new URL('login/index.html', appRoot).href);
    return;
  }

  try {
    const user = await Api.get(window.DEVCONNECT.endpoints.me, { auth: true });
    showUser(user);
  } catch (error) {
    if (error.status === 401) {
      logout();
      return;
    }

    gate.replaceChildren();
    const message = document.createElement('p');
    message.textContent = error.message;
    const retry = document.createElement('button');
    retry.type = 'button';
    retry.textContent = 'Tentar novamente';
    retry.addEventListener('click', authenticatePage);
    const leave = document.createElement('button');
    leave.type = 'button';
    leave.textContent = 'Sair';
    leave.addEventListener('click', logout);
    gate.append(message, retry, leave);
  }
}

createShell();
document.querySelectorAll('[data-logout]').forEach((button) => {
  button.addEventListener('click', logout);
});
window.addEventListener('pageshow', (event) => {
  if (event.persisted) authenticatePage();
});
authenticatePage();
