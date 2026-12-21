-- Fase 1: empresas, usuarios, roles por empresa y refresh tokens

CREATE TABLE empresa (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  ruc              CHAR(11)     NOT NULL,
  razon_social     VARCHAR(200) NOT NULL,
  nombre_comercial VARCHAR(200),
  direccion        VARCHAR(300),
  ubigeo           CHAR(6),
  email            VARCHAR(150),
  telefono         VARCHAR(30),
  activo           BOOLEAN      NOT NULL DEFAULT TRUE,
  creado_en        DATETIME(6)  NOT NULL,
  actualizado_en   DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_empresa_ruc UNIQUE (ruc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE usuario (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  nombre             VARCHAR(150) NOT NULL,
  email              VARCHAR(150) NOT NULL,
  password_hash      VARCHAR(100) NOT NULL,
  superadmin         BOOLEAN      NOT NULL DEFAULT FALSE,
  activo             BOOLEAN      NOT NULL DEFAULT TRUE,
  debe_cambiar_clave BOOLEAN      NOT NULL DEFAULT FALSE,
  ultimo_acceso      DATETIME(6),
  creado_en          DATETIME(6)  NOT NULL,
  actualizado_en     DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_usuario_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE usuario_empresa (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  usuario_id     BIGINT      NOT NULL,
  empresa_id     BIGINT      NOT NULL,
  rol            VARCHAR(20) NOT NULL,
  creado_en      DATETIME(6) NOT NULL,
  actualizado_en DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_usuario_empresa UNIQUE (usuario_id, empresa_id),
  CONSTRAINT fk_ue_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE,
  CONSTRAINT fk_ue_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE refresh_token (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  usuario_id BIGINT      NOT NULL,
  token_hash CHAR(64)    NOT NULL,
  expira_en  DATETIME(6) NOT NULL,
  revocado   BOOLEAN     NOT NULL DEFAULT FALSE,
  creado_en  DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
  CONSTRAINT fk_rt_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX ix_refresh_usuario ON refresh_token (usuario_id);
