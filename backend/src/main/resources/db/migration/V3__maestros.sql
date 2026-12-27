-- Fase 3: maestros. Todas las tablas de negocio llevan empresa_id (@TenantId de Hibernate),
-- version (bloqueo optimista) y auditoría (creado_por, actualizado_por).

ALTER TABLE empresa ADD COLUMN cuenta_detracciones VARCHAR(20) NULL AFTER telefono;

CREATE TABLE categoria (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT       NOT NULL,
  nombre          VARCHAR(100) NOT NULL,
  descripcion     VARCHAR(300),
  activo          BOOLEAN      NOT NULL DEFAULT TRUE,
  version         BIGINT       NOT NULL DEFAULT 0,
  creado_en       DATETIME(6)  NOT NULL,
  actualizado_en  DATETIME(6)  NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_categoria_nombre UNIQUE (empresa_id, nombre),
  CONSTRAINT fk_categoria_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE producto (
  id                BIGINT         NOT NULL AUTO_INCREMENT,
  empresa_id        BIGINT         NOT NULL,
  codigo            VARCHAR(30)    NOT NULL,
  descripcion       VARCHAR(250)   NOT NULL,
  categoria_id      BIGINT,
  unidad_medida     VARCHAR(3)     NOT NULL,
  afectacion_igv    CHAR(2)        NOT NULL,
  -- Precio de venta con IGV incluido; el valor unitario sin IGV se calcula al vender.
  precio_venta      DECIMAL(20,10) NOT NULL,
  controla_stock    BOOLEAN        NOT NULL DEFAULT TRUE,
  stock_minimo      DECIMAL(14,4),
  codigo_detraccion CHAR(3),
  activo            BOOLEAN        NOT NULL DEFAULT TRUE,
  version           BIGINT         NOT NULL DEFAULT 0,
  creado_en         DATETIME(6)    NOT NULL,
  actualizado_en    DATETIME(6)    NOT NULL,
  creado_por        BIGINT,
  actualizado_por   BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_producto_codigo UNIQUE (empresa_id, codigo),
  CONSTRAINT fk_producto_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_producto_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id),
  CONSTRAINT ck_producto_precio CHECK (precio_venta >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX ix_producto_categoria ON producto (empresa_id, categoria_id);

-- Datos de cada imagen. El contenido va en otra tabla para que los listados nunca lo lean.
CREATE TABLE producto_imagen (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT       NOT NULL,
  producto_id     BIGINT       NOT NULL,
  -- 1 es la principal. Anulable para poder reordenar sin chocar con el UNIQUE.
  orden           TINYINT,
  nombre_archivo  VARCHAR(200) NOT NULL,
  tipo_mime       VARCHAR(30)  NOT NULL,
  tamano_bytes    INT          NOT NULL,
  sha256          CHAR(64)     NOT NULL,
  version         BIGINT       NOT NULL DEFAULT 0,
  creado_en       DATETIME(6)  NOT NULL,
  actualizado_en  DATETIME(6)  NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  -- Como máximo 3 imágenes por producto, aunque dos subidas lleguen a la vez.
  CONSTRAINT uk_imagen_orden UNIQUE (producto_id, orden),
  CONSTRAINT ck_imagen_orden CHECK (orden BETWEEN 1 AND 3),
  CONSTRAINT fk_imagen_producto FOREIGN KEY (producto_id) REFERENCES producto (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE producto_imagen_contenido (
  imagen_id BIGINT     NOT NULL,
  contenido MEDIUMBLOB NOT NULL,
  PRIMARY KEY (imagen_id),
  CONSTRAINT fk_contenido_imagen FOREIGN KEY (imagen_id) REFERENCES producto_imagen (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE cliente (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id       BIGINT       NOT NULL,
  tipo_documento   CHAR(1)      NOT NULL,
  numero_documento VARCHAR(15)  NOT NULL,
  nombre           VARCHAR(200) NOT NULL,
  direccion        VARCHAR(300),
  email            VARCHAR(150),
  telefono         VARCHAR(30),
  activo           BOOLEAN      NOT NULL DEFAULT TRUE,
  version          BIGINT       NOT NULL DEFAULT 0,
  creado_en        DATETIME(6)  NOT NULL,
  actualizado_en   DATETIME(6)  NOT NULL,
  creado_por       BIGINT,
  actualizado_por  BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_cliente_documento UNIQUE (empresa_id, tipo_documento, numero_documento),
  CONSTRAINT fk_cliente_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE proveedor (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id       BIGINT       NOT NULL,
  tipo_documento   CHAR(1)      NOT NULL,
  numero_documento VARCHAR(15)  NOT NULL,
  nombre           VARCHAR(200) NOT NULL,
  direccion        VARCHAR(300),
  email            VARCHAR(150),
  telefono         VARCHAR(30),
  activo           BOOLEAN      NOT NULL DEFAULT TRUE,
  version          BIGINT       NOT NULL DEFAULT 0,
  creado_en        DATETIME(6)  NOT NULL,
  actualizado_en   DATETIME(6)  NOT NULL,
  creado_por       BIGINT,
  actualizado_por  BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_proveedor_documento UNIQUE (empresa_id, tipo_documento, numero_documento),
  CONSTRAINT fk_proveedor_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE almacen (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT       NOT NULL,
  codigo          VARCHAR(10)  NOT NULL,
  nombre          VARCHAR(100) NOT NULL,
  direccion       VARCHAR(300),
  activo          BOOLEAN      NOT NULL DEFAULT TRUE,
  version         BIGINT       NOT NULL DEFAULT 0,
  creado_en       DATETIME(6)  NOT NULL,
  actualizado_en  DATETIME(6)  NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_almacen_codigo UNIQUE (empresa_id, codigo),
  CONSTRAINT fk_almacen_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE serie (
  id               BIGINT      NOT NULL AUTO_INCREMENT,
  empresa_id       BIGINT      NOT NULL,
  tipo_comprobante CHAR(2)     NOT NULL,
  serie            CHAR(4)     NOT NULL,
  -- Último correlativo usado; el siguiente comprobante usa correlativo + 1.
  correlativo      BIGINT      NOT NULL DEFAULT 0,
  activo           BOOLEAN     NOT NULL DEFAULT TRUE,
  version          BIGINT      NOT NULL DEFAULT 0,
  creado_en        DATETIME(6) NOT NULL,
  actualizado_en   DATETIME(6) NOT NULL,
  creado_por       BIGINT,
  actualizado_por  BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_serie UNIQUE (empresa_id, tipo_comprobante, serie),
  CONSTRAINT fk_serie_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT ck_serie_correlativo CHECK (correlativo >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tipo_cambio (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT        NOT NULL,
  fecha           DATE          NOT NULL,
  compra          DECIMAL(10,3) NOT NULL,
  venta           DECIMAL(10,3) NOT NULL,
  version         BIGINT        NOT NULL DEFAULT 0,
  creado_en       DATETIME(6)   NOT NULL,
  actualizado_en  DATETIME(6)   NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_tipo_cambio_fecha UNIQUE (empresa_id, fecha),
  CONSTRAINT fk_tipo_cambio_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT ck_tipo_cambio CHECK (compra > 0 AND venta > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
