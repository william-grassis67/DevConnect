'use strict';

window.DEVCONNECT = Object.freeze({
  apiUrl: 'http://localhost:8080',
  endpoints: Object.freeze({
    register: '/api/auth/register',
    login: '/api/auth/login',
    me: '/api/auth/me',
    users: '/api/users',
    userSearch: '/api/users/search'
  }),
  sessionKey: 'devconnect:token',
  userFields: Object.freeze(['id', 'nome', 'nickname', 'email'])
});
