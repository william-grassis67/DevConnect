'use strict';

const userPagesRoot = new URL('../', document.currentScript.src);
const usersEndpoint = window.DEVCONNECT.endpoints.users;

function onAuthenticated(callback) {
  let started = false;
  const start = () => {
    if (started || !window.DEVCONNECT_USER) return;
    started = true;
    callback(window.DEVCONNECT_USER);
  };
  document.addEventListener('devconnect:authenticated', start);
  start();
}

function redirectToLoginIfUnauthorized(error) {
  if (error.status !== 401) return false;
  Api.session.clear();
  location.replace(new URL('login/index.html', userPagesRoot).href);
  return true;
}

function imageUrl(path) {
  return path ? new URL(path, window.DEVCONNECT.apiUrl).href : '';
}

function makeAvatar(user, className = 'user-avatar') {
  const wrapper = document.createElement('span');
  wrapper.className = className;
  const fallback = document.createElement('span');
  fallback.className = 'avatar-initial';
  fallback.textContent = (user.nome || user.nickname || '?').trim().charAt(0).toUpperCase();
  wrapper.append(fallback);

  if (user.avatarUrl) {
    const image = document.createElement('img');
    image.alt = '';
    image.src = imageUrl(user.avatarUrl);
    image.addEventListener('load', () => { fallback.hidden = true; });
    image.addEventListener('error', () => { image.remove(); });
    wrapper.append(image);
  }
  return wrapper;
}

function makeFollowButton(user, onChange) {
  const button = document.createElement('button');
  button.type = 'button';
  button.hidden = String(user.id) === String(window.DEVCONNECT_USER?.id);
  button.className = `secondary-button follow-button${user.following ? ' is-following' : ''}`;
  button.textContent = user.following ? 'Seguindo' : 'Seguir';
  button.setAttribute('aria-pressed', String(user.following));
  button.addEventListener('click', async () => {
    button.disabled = true;
    try {
      const response = user.following
        ? await Api.delete(`${usersEndpoint}/${user.id}/follow`, { auth: true })
        : await Api.post(`${usersEndpoint}/${user.id}/follow`, undefined, { auth: true });
      user.following = response.following;
      button.textContent = user.following ? 'Seguindo' : 'Seguir';
      button.classList.toggle('is-following', user.following);
      button.setAttribute('aria-pressed', String(user.following));
      onChange?.(user, response);
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) {
        const status = button.closest('[data-list-item]')?.querySelector('.item-status')
          || document.getElementById('search-status')
          || document.getElementById('profile-status');
        if (status) status.textContent = error.message;
      }
    } finally {
      button.disabled = false;
    }
  });
  return button;
}

function makeUserRow(user, onFollowChange) {
  const row = document.createElement('article');
  row.className = 'user-result panel';
  row.dataset.listItem = '';
  const link = document.createElement('a');
  link.className = 'user-result-link';
  link.href = new URL(`profile/index.html?id=${encodeURIComponent(user.id)}`, userPagesRoot).href;
  link.append(makeAvatar(user));
  const identity = document.createElement('span');
  identity.className = 'user-result-identity';
  const name = document.createElement('strong');
  name.textContent = user.nome;
  const nickname = document.createElement('small');
  nickname.textContent = `@${user.nickname}`;
  identity.append(name, nickname);
  link.append(identity);
  const action = makeFollowButton(user, onFollowChange);
  const status = document.createElement('small');
  status.className = 'item-status';
  status.setAttribute('role', 'status');
  row.append(link, action, status);
  return row;
}

function initializeSearch() {
  const input = document.getElementById('user-search');
  const results = document.getElementById('search-results');
  const status = document.getElementById('search-status');
  const empty = document.getElementById('search-empty');
  const loadMore = document.getElementById('load-more-results');
  let debounceTimer;
  let currentQuery = '';
  let nextPage = 0;

  async function search(query, page, append = false) {
    currentQuery = query.trim();
    if (!currentQuery) {
      results.replaceChildren();
      loadMore.hidden = true;
      empty.hidden = false;
      status.textContent = 'Digite para encontrar pessoas na comunidade.';
      return;
    }

    empty.hidden = true;
    loadMore.disabled = true;
    status.textContent = 'Buscando pessoas…';
    try {
      const params = new URLSearchParams({ query: currentQuery, page: String(page), size: '20' });
      const response = await Api.get(`${window.DEVCONNECT.endpoints.userSearch}?${params}`, { auth: true });
      if (currentQuery !== query.trim()) return;
      if (!append) results.replaceChildren();
      response.content.forEach((user) => {
        results.append(makeUserRow(user, () => {
            status.textContent = user.following
              ? `Você agora segue @${user.nickname}.`
              : `Você deixou de seguir @${user.nickname}.`;
        }));
      });
      nextPage = response.page + 1;
      loadMore.hidden = !response.hasNext;
      status.textContent = response.totalElements
        ? `${response.totalElements} pessoa${response.totalElements === 1 ? '' : 's'} encontrada${response.totalElements === 1 ? '' : 's'}.`
        : 'Nenhuma pessoa encontrada para essa busca.';
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) status.textContent = error.message;
      loadMore.hidden = true;
    } finally {
      loadMore.disabled = false;
    }
  }

  input.addEventListener('input', () => {
    window.clearTimeout(debounceTimer);
    const query = input.value;
    debounceTimer = window.setTimeout(() => search(query, 0), 300);
  });
  loadMore.addEventListener('click', () => search(currentQuery, nextPage, true));
}

function initializeProfile() {
  const profileStatus = document.getElementById('profile-status');
  const profileImage = document.getElementById('profile-avatar');
  const profileFallback = document.getElementById('profile-avatar-fallback');
  const followButton = document.getElementById('follow-profile');
  const editButton = document.getElementById('edit-profile');
  const editDialog = document.getElementById('edit-profile-dialog');
  const editForm = document.getElementById('edit-profile-form');
  const editStatus = document.getElementById('edit-profile-status');
  const fileInput = document.getElementById('avatar-file');
  const previewImage = document.getElementById('edit-avatar-preview');
  const previewFallback = document.getElementById('edit-avatar-fallback');
  const removeAvatarButton = document.getElementById('remove-avatar');
  const connectionsDialog = document.getElementById('connections-dialog');
  const connectionsList = document.getElementById('connections-list');
  const connectionsStatus = document.getElementById('connections-status');
  const loadMoreConnections = document.getElementById('load-more-connections');
  let profile;
  let selectedAvatar;
  let previewUrl;
  let connectionsType;
  let connectionsPage = 0;
  let connectionsHasNext = false;

  function showProfile() {
    if (!profile) return;
    document.getElementById('profile-name').textContent = profile.nome;
    document.getElementById('profile-nickname').textContent = `@${profile.nickname}`;
    document.getElementById('profile-bio').textContent = profile.bio || 'Este perfil ainda não tem uma biografia.';
    document.getElementById('profile-post-count').textContent = profile.postCount;
    document.getElementById('profile-follower-count').textContent = profile.followerCount;
    document.getElementById('profile-following-count').textContent = profile.followingCount;
    document.getElementById('publications-label').textContent = `${profile.postCount} publicações`;
    followButton.hidden = profile.ownProfile;
    editButton.hidden = !profile.ownProfile;
    followButton.textContent = profile.following ? 'Seguindo' : 'Seguir';
    followButton.classList.toggle('is-following', profile.following);
    followButton.setAttribute('aria-pressed', String(profile.following));

    profileFallback.textContent = profile.nome.trim().charAt(0).toUpperCase();
    profileFallback.hidden = Boolean(profile.avatarUrl);
    profileImage.hidden = !profile.avatarUrl;
    profileImage.onerror = () => {
      profileImage.hidden = true;
      profileFallback.hidden = false;
    };
    if (profile.avatarUrl) profileImage.src = imageUrl(profile.avatarUrl);

    if (profile.ownProfile && window.updateDevConnectUser) {
      window.updateDevConnectUser({
        ...window.DEVCONNECT_USER,
        nome: profile.nome,
        nickname: profile.nickname
      });
    }
  }

  function reflectFollowChange(target, response) {
    if (profile.id === target.id) {
      profile.following = response.following;
      profile.followerCount = response.targetFollowerCount;
    }
    if (profile.ownProfile) profile.followingCount = response.currentFollowingCount;
    showProfile();
  }

  async function loadProfile(authenticatedUser) {
    const id = new URLSearchParams(location.search).get('id');
    const url = id
      ? `${usersEndpoint}/${encodeURIComponent(id)}/profile`
      : `${usersEndpoint}/me`;
    profileStatus.textContent = 'Carregando perfil…';
    try {
      profile = await Api.get(url, { auth: true });
      showProfile();
      profileStatus.textContent = '';
      if (!id && authenticatedUser && profile.id !== authenticatedUser.id) {
        profileStatus.textContent = 'Os dados do perfil autenticado foram atualizados.';
      }
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) profileStatus.textContent = error.message;
    }
  }

  followButton.addEventListener('click', async () => {
    followButton.disabled = true;
    try {
      const response = profile.following
        ? await Api.delete(`${usersEndpoint}/${profile.id}/follow`, { auth: true })
        : await Api.post(`${usersEndpoint}/${profile.id}/follow`, undefined, { auth: true });
      reflectFollowChange(profile, response);
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) profileStatus.textContent = error.message;
    } finally {
      followButton.disabled = false;
    }
  });

  document.querySelectorAll('[data-list]').forEach((button) => {
    button.addEventListener('click', () => {
      if (!profile) return;
      connectionsType = button.dataset.list;
      connectionsPage = 0;
      connectionsList.replaceChildren();
      connectionsDialog.showModal();
      document.getElementById('connections-title').textContent =
        connectionsType === 'followers' ? 'Seguidores' : 'Pessoas seguindo';
      loadConnections(0, false);
    });
  });

  async function loadConnections(page, append) {
    if (!profile || !connectionsType) return;
    connectionsStatus.textContent = 'Carregando lista…';
    loadMoreConnections.disabled = true;
    try {
      const params = new URLSearchParams({ page: String(page), size: '20' });
      const response = await Api.get(
        `${usersEndpoint}/${profile.id}/${connectionsType}?${params}`,
        { auth: true });
      if (!append) connectionsList.replaceChildren();
      response.content.forEach((user) => {
        connectionsList.append(makeUserRow(user, (updatedUser, followResponse) => {
          if (profile.ownProfile) profile.followingCount = followResponse.currentFollowingCount;
          if (updatedUser.id === profile.id) reflectFollowChange(updatedUser, followResponse);
          else showProfile();
        }));
      });
      connectionsPage = response.page + 1;
      connectionsHasNext = response.hasNext;
      loadMoreConnections.hidden = !connectionsHasNext;
      connectionsStatus.textContent = response.totalElements
        ? `${response.totalElements} pessoa${response.totalElements === 1 ? '' : 's'}.`
        : 'Esta lista ainda está vazia.';
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) connectionsStatus.textContent = error.message;
      loadMoreConnections.hidden = true;
    } finally {
      loadMoreConnections.disabled = false;
    }
  }

  loadMoreConnections.addEventListener('click', () => {
    if (connectionsHasNext) loadConnections(connectionsPage, true);
  });

  editButton.addEventListener('click', () => {
    editForm.elements.namedItem('nome').value = profile.nome;
    editForm.elements.namedItem('nickname').value = profile.nickname;
    editForm.elements.namedItem('bio').value = profile.bio || '';
    fileInput.value = '';
    selectedAvatar = null;
    editStatus.textContent = '';
    setEditPreview(profile.avatarUrl);
    editDialog.showModal();
  });

  function setEditPreview(url) {
    previewFallback.textContent = profile.nome.trim().charAt(0).toUpperCase();
    previewFallback.hidden = Boolean(url);
    previewImage.hidden = !url;
    previewImage.onerror = () => {
      previewImage.hidden = true;
      previewFallback.hidden = false;
    };
    if (url) previewImage.src = imageUrl(url);
    removeAvatarButton.hidden = !profile.avatarUrl || Boolean(selectedAvatar);
  }

  fileInput.addEventListener('change', () => {
    const file = fileInput.files?.[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      editStatus.textContent = 'A foto deve ter no máximo 5 MB.';
      fileInput.value = '';
      return;
    }
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      editStatus.textContent = 'Escolha uma imagem JPEG, PNG ou WebP.';
      fileInput.value = '';
      return;
    }
    selectedAvatar = file;
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = URL.createObjectURL(file);
    previewImage.src = previewUrl;
    previewImage.hidden = false;
    previewFallback.hidden = true;
    removeAvatarButton.hidden = true;
    editStatus.textContent = '';
  });

  removeAvatarButton.addEventListener('click', async () => {
    removeAvatarButton.disabled = true;
    editStatus.textContent = 'Removendo foto…';
    try {
      profile = await Api.delete(`${usersEndpoint}/me/avatar`, { auth: true });
      showProfile();
      selectedAvatar = null;
      setEditPreview(null);
      editStatus.textContent = 'Foto removida.';
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) editStatus.textContent = error.message;
    } finally {
      removeAvatarButton.disabled = false;
    }
  });

  editForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!editForm.reportValidity()) return;
    const saveButton = document.getElementById('save-profile');
    saveButton.disabled = true;
    editStatus.textContent = 'Salvando alterações…';
    let profileSaved = false;
    try {
      const updatedProfile = await Api.put(`${usersEndpoint}/me/profile`, {
        nome: editForm.elements.namedItem('nome').value.trim(),
        nickname: editForm.elements.namedItem('nickname').value.trim(),
        bio: editForm.elements.namedItem('bio').value.trim()
      }, { auth: true });
      profile = updatedProfile;
      profileSaved = true;
      showProfile();

      if (selectedAvatar) {
        const formData = new FormData();
        formData.append('file', selectedAvatar);
        profile = await Api.post(`${usersEndpoint}/me/avatar`, formData, { auth: true });
        showProfile();
      }
      editStatus.textContent = 'Alterações salvas.';
      editDialog.close();
      profileStatus.textContent = 'Perfil atualizado.';
    } catch (error) {
      if (!redirectToLoginIfUnauthorized(error)) {
        editStatus.textContent = profileSaved
          ? `Os dados foram salvos, mas a foto não foi atualizada: ${error.message}`
          : error.message;
      }
      showProfile();
    } finally {
      saveButton.disabled = false;
    }
  });

  document.querySelectorAll('[data-close-dialog]').forEach((button) => {
    button.addEventListener('click', () => {
      document.getElementById(button.dataset.closeDialog).close();
    });
  });
  editDialog.addEventListener('close', () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;
    selectedAvatar = null;
  });
  document.getElementById('share-profile').addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(location.href);
      profileStatus.textContent = 'Link do perfil copiado.';
    } catch {
      profileStatus.textContent = 'Não foi possível copiar o link neste navegador.';
    }
  });

  onAuthenticated(loadProfile);
}

if (document.body.dataset.page === 'explore') onAuthenticated(initializeSearch);
if (document.body.dataset.page === 'profile') initializeProfile();
