'use strict';

const Api = (() => {
  const { sessionKey, apiUrl } = window.DEVCONNECT;

  const session = {
    get() {
      return sessionStorage.getItem(sessionKey) || localStorage.getItem(sessionKey);
    },
    set(token, persist) {
      this.clear();
      (persist ? localStorage : sessionStorage).setItem(sessionKey, token);
    },
    clear() {
      sessionStorage.removeItem(sessionKey);
      localStorage.removeItem(sessionKey);
    }
  };

  class ApiError extends Error {
    constructor(message, status = 0, code = '') {
      super(message);
      this.name = 'ApiError';
      this.status = status;
      this.code = code;
    }
  }

  async function request(path, { method = 'GET', body, auth = false } = {}) {
    const headers = { Accept: 'application/json' };
    const isFormData = body instanceof FormData;
    if (body !== undefined && !isFormData) headers['Content-Type'] = 'application/json';
    if (auth) {
      const token = session.get();
      if (!token) throw new ApiError('Sua sessão terminou. Entre novamente.', 401);
      headers.Authorization = `Bearer ${token}`;
    }

    let response;
    try {
      response = await fetch(`${apiUrl}${path}`, {
        method,
        headers,
        body: body === undefined || isFormData ? body : JSON.stringify(body),
        signal: AbortSignal.timeout(10000)
      });
    } catch (error) {
      const message = error.name === 'TimeoutError'
        ? 'A conexão com o servidor excedeu o tempo limite.'
        : 'Não foi possível conectar ao servidor. Verifique se o backend está ativo e se o CORS permite esta origem.';
      throw new ApiError(message);
    }

    const data = response.status === 204 ? null : await response.json().catch(() => null);
    if (!response.ok) {
      const details = data?.details && Object.values(data.details).join(' ');
      const message = details || data?.message || `Erro no servidor (${response.status}).`;
      if (auth && response.status === 401) session.clear();
      throw new ApiError(message, response.status, data?.code || '');
    }
    return data;
  }

  return Object.freeze({
    session,
    request,
    get: (path, options) => request(path, { ...options, method: 'GET' }),
    post: (path, body, options) => request(path, { ...options, method: 'POST', body }),
    put: (path, body, options) => request(path, { ...options, method: 'PUT', body }),
    patch: (path, body, options) => request(path, { ...options, method: 'PATCH', body }),
    delete: (path, options) => request(path, { ...options, method: 'DELETE' })
  });
})();
