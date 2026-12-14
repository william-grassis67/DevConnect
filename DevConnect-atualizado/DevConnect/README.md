# DevConnect Frontend

Frontend local em HTML, CSS e JavaScript puro, integrado à API Spring Boot.

## Pré-requisitos

- Python 3 para servir os arquivos estáticos.
- Backend DevConnect configurado e iniciado na porta `8080`.
- MySQL ou MariaDB local iniciado e configurado para o backend.

## Iniciar

Em um terminal, inicie o MySQL/MariaDB e depois o backend. Instruções para criar
o banco, configurar o `.env` e iniciar o Spring Boot estão em
[`../../DevConnect/README.md`](../../DevConnect/README.md).

Em outro terminal, nesta pasta:

```bash
python3 -m http.server 5500
```

Abra <http://localhost:5500>. O servidor estático usa a porta `5500` e chama
`http://localhost:8080`. Não é necessário instalar dependências ou executar um
processo de build.

## Integração implementada

- `POST /api/auth/register`: cadastro com `nome`, `nickname`, `email` e `senha`.
- `POST /api/auth/login`: login com `email` e `password`; guarda
  `accessToken` (`Bearer`) na sessão.
- `GET /api/auth/me`: consulta autenticada do perfil (`id`, `nome`, `nickname`,
  `email`) e proteção de todas as páginas privadas.
- `GET /api/users/me` e `GET /api/users/{id}/profile`: carregam os dados do
  perfil, biografia, avatar e estatísticas de seguidores.
- `GET /api/users/search?query=...&page=0&size=20`: pesquisa paginada por nome
  de exibição ou username.
- `POST /api/users/{id}/follow` e `DELETE /api/users/{id}/follow`: seguem ou
  deixam de seguir um usuário.
- `GET /api/users/{id}/followers` e `/api/users/{id}/following`: listam
  seguidores e pessoas seguidas, com paginação.
- `PUT /api/users/me/profile`: atualiza nome, username e biografia.
- `POST /api/users/me/avatar` (`multipart/form-data`, campo `file`) e
  `DELETE /api/users/me/avatar`: atualizam ou removem a foto.
- `GET /api/users/{id}/avatar`: entrega a imagem de perfil pública.
- A URL-base da API e os caminhos autenticados ficam em `js/config.js`.
- O token é apagado ao sair ou quando `/api/auth/me` retorna `401`. Não existe
  endpoint de logout no backend.

## Navegação privada

Cada seção tem sua própria página: `feed/`, `explore/`, `profile/`,
`communities/`, `messages/`, `notifications/` e `settings/`. Pesquisa,
visualização de perfil, edição de perfil, upload/remoção da foto e listas de
seguidores estão conectadas à API. A página antiga `home/` encaminha para o
feed. Sidebar, barra móvel, autenticação e logout são compartilhados por
`js/app-shell.js` e `css/app.css`.

Publicações, comunidades, mensagens e notificações ainda não possuem endpoints.
O perfil exibe o estado vazio para publicações, sem simular conteúdo ou enviar
requisições inexistentes.
