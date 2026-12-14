# DevConnect Backend

Backend REST do DevConnect com Java 21, Spring Boot, MariaDB/MySQL, Spring Data
JPA, Spring Security, JWT, Bean Validation e Flyway.

## Requisitos

- Java 21
- MySQL 8+ (ou MariaDB compatível)
- Maven 3.9+ ou o Maven Wrapper incluído (`./mvnw`)

### Arch Linux

Atualize o sistema e instale Java 21 e Maven:

```bash
sudo pacman -Syu
sudo pacman -S jdk21-openjdk maven
sudo archlinux-java set java-21-openjdk
java -version
mvn -version
```

O MySQL não é distribuído nos repositórios oficiais do Arch. A opção compatível
disponível nos repositórios é MariaDB:

```bash
sudo pacman -S mariadb
sudo mariadb-install-db --user=mysql --basedir=/usr --datadir=/var/lib/mysql
sudo systemctl enable --now mariadb
```

Se estiver usando MySQL instalado por outro meio, inicie o serviço correspondente
e use a URL de conexão indicada pela instalação.

## Banco de dados

Conecte-se ao servidor local:

```bash
sudo mariadb
```

Crie o banco e um usuário de desenvolvimento (substitua a senha de exemplo):

```sql
CREATE DATABASE devconnect_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'devconnect'@'localhost' IDENTIFIED BY 'substitua-esta-senha';
GRANT ALL PRIVILEGES ON devconnect_db.* TO 'devconnect'@'localhost';
```

Saia do cliente com `exit`. O Hibernate está em `ddl-auto=validate`; a criação e
alteração do schema ficará a cargo das migrações Flyway adicionadas em
`src/main/resources/db/migration`.

## Variáveis de ambiente

Copie o exemplo para um arquivo local, ignorado pelo Git, e preencha as
credenciais e uma chave JWT forte:

```bash
cp .env.example .env
openssl rand -base64 32
```

O Spring Boot importa esse `.env` automaticamente como arquivo de propriedades.
Cole a saída do comando em `JWT_SECRET` e substitua a senha ilustrativa.

Gere uma chave forte para assinar JWTs e coloque-a em `JWT_SECRET` no `.env`.
Por exemplo, gere uma chave com `openssl rand -base64 32` e use o resultado.
`JWT_EXPIRATION` define a duração do token em milissegundos (padrão: 3600000).

As demais variáveis são `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` e `SERVER_PORT`.
A URL padrão é `jdbc:mariadb://localhost:3306/devconnect_db` e a porta padrão
é `8080`. Não coloque credenciais reais em arquivos versionados.
O CORS local permite `http://localhost:5500`, `http://localhost:3000` e
`http://localhost:5173`, configurados uma única vez em `SecurityConfig.java`.

## Executar

Na raiz deste módulo:

```bash
./mvnw spring-boot:run
```

O endpoint de health do Actuator fica disponível em
`http://localhost:8080/actuator/health`. As rotas de autenticação são:

- `POST /api/auth/register` — recebe `nome`, `nickname`, `email` e `senha`; cria
  usuário e retorna `id`, `nome`, `nickname` e `email`.
- `POST /api/auth/login` — recebe `email` e `password`; retorna `accessToken` e
  `tokenType: "Bearer"`.
- `GET /api/auth/me` — exige `Authorization: Bearer <accessToken>` e retorna
  `id`, `nome`, `nickname` e `email`.

As demais rotas de negócio exigem JWT válido. As senhas são armazenadas com
BCrypt. Hibernate usa `ddl-auto=validate`. A migration `V2__user_profiles_and_follows.sql`
adiciona biografia e referência do avatar e cria a tabela `user_follows` com
chaves estrangeiras, índices e unicidade por par de usuários. O Flyway aplica
as migrations automaticamente ao iniciar; os usuários existentes são mantidos.

## Perfis e seguidores

Todas as rotas abaixo exigem `Authorization: Bearer <accessToken>`, exceto a
leitura pública do arquivo de avatar:

- `GET /api/users/me` e `GET /api/users/{id}/profile` — perfil e estatísticas.
- `GET /api/users/search?query=...&page=0&size=20` — pesquisa paginada por nome
  ou username (máximo de 50 resultados por página).
- `POST /api/users/{id}/follow` e `DELETE /api/users/{id}/follow` — seguir e
  deixar de seguir; o usuário autenticado é identificado pelo JWT.
- `GET /api/users/{id}/followers?page=0&size=20` e
  `GET /api/users/{id}/following?page=0&size=20` — listas paginadas.
- `PUT /api/users/me/profile` — recebe `nome`, `nickname` e `bio`.
- `POST /api/users/me/avatar` — upload `multipart/form-data`, campo `file`;
  JPEG, PNG ou WebP, limite de 5 MB.
- `DELETE /api/users/me/avatar` — remove a foto.
- `GET /api/users/{id}/avatar` — arquivo de imagem do perfil, acessível sem JWT.

Avatares são salvos fora do banco em `./uploads/avatars` por padrão. Para mudar
o diretório local, configure `AVATAR_STORAGE_DIR`. O banco guarda somente a chave
do arquivo. Não é necessário criar tabelas manualmente; o Flyway migra o schema
na próxima inicialização.

## Frontend local

O frontend está separado em `../DevConnect-atualizado/DevConnect` e usa HTML,
CSS e JavaScript sem etapa de build. Com Python 3 instalado, abra outro terminal:

```bash
cd ../DevConnect-atualizado/DevConnect
python3 -m http.server 5500
```

Abra `http://localhost:5500`. O frontend chama a API em `http://localhost:8080`;
essa origem já está incluída na configuração CORS local. A sessão usa o JWT retornado
no login (sessionStorage; ou localStorage quando “Lembrar de mim” estiver ativo).
O logout remove o token no navegador; o backend não possui endpoint de logout.

## Testes e pacote

Os testes usam H2 em memória e não precisam de um servidor MySQL:

```bash
./mvnw clean test
./mvnw package
```
