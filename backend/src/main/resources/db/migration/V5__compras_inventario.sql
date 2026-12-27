-- Fase 4: compras e inventario valorizado a costo promedio ponderado.
-- Precisión: importes DECIMAL(14,2), cantidades DECIMAL(14,4), precios unitarios DECIMAL(20,10),
-- costos unitarios DECIMAL(18,6) y valores de saldo DECIMAL(20,6) (se muestran a 2 decimales).

CREATE TABLE comprobante_compra (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id           BIGINT        NOT NULL,
  proveedor_id         BIGINT        NOT NULL,
  -- Copia del proveedor al registrar: el comprobante no cambia si luego se edita el proveedor.
  proveedor_documento  VARCHAR(20)   NOT NULL,
  proveedor_nombre     VARCHAR(200)  NOT NULL,
  tipo_comprobante     CHAR(2)       NOT NULL,
  serie                VARCHAR(4)    NOT NULL,
  numero               INT           NOT NULL,
  fecha_emision        DATE          NOT NULL,
  almacen_id           BIGINT        NOT NULL,
  moneda               CHAR(3)       NOT NULL,
  tipo_cambio          DECIMAL(10,3) NOT NULL,
  total_base           DECIMAL(14,2) NOT NULL,
  total_igv            DECIMAL(14,2) NOT NULL,
  total                DECIMAL(14,2) NOT NULL,
  observacion          VARCHAR(300),
  estado               VARCHAR(12)   NOT NULL,
  motivo_anulacion     VARCHAR(300),
  version              BIGINT        NOT NULL DEFAULT 0,
  creado_en            DATETIME(6)   NOT NULL,
  actualizado_en       DATETIME(6)   NOT NULL,
  creado_por           BIGINT,
  actualizado_por      BIGINT,
  PRIMARY KEY (id),
  -- El mismo comprobante de un proveedor no se registra dos veces.
  CONSTRAINT uk_compra_comprobante UNIQUE (empresa_id, proveedor_id, tipo_comprobante, serie, numero),
  CONSTRAINT ck_compra_tipo_cambio CHECK (tipo_cambio > 0),
  CONSTRAINT fk_compra_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_compra_proveedor FOREIGN KEY (proveedor_id) REFERENCES proveedor (id),
  CONSTRAINT fk_compra_almacen FOREIGN KEY (almacen_id) REFERENCES almacen (id),
  INDEX ix_compra_fecha (empresa_id, fecha_emision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comprobante_compra_linea (
  id                   BIGINT         NOT NULL AUTO_INCREMENT,
  compra_id            BIGINT         NOT NULL,
  numero               INT            NOT NULL,
  producto_id          BIGINT         NOT NULL,
  producto_codigo      VARCHAR(30)    NOT NULL,
  producto_descripcion VARCHAR(250)   NOT NULL,
  cantidad             DECIMAL(14,4)  NOT NULL,
  -- En la moneda del comprobante, IGV incluido, tal como figura en él.
  precio_unitario      DECIMAL(20,10) NOT NULL,
  importe              DECIMAL(14,2)  NOT NULL,
  base                 DECIMAL(14,2)  NOT NULL,
  igv                  DECIMAL(14,2)  NOT NULL,
  -- En soles y sin el IGV que es crédito fiscal: el que entra al kardex.
  costo_unitario       DECIMAL(18,6)  NOT NULL,
  -- Precio de venta con IGV que la compra dejó en el producto.
  precio_venta         DECIMAL(20,10) NOT NULL,
  controla_stock       BOOLEAN        NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_compra_linea UNIQUE (compra_id, numero),
  CONSTRAINT ck_compra_linea_cantidad CHECK (cantidad > 0),
  CONSTRAINT ck_compra_linea_precio CHECK (precio_unitario >= 0 AND precio_venta >= 0),
  CONSTRAINT fk_compra_linea_compra FOREIGN KEY (compra_id) REFERENCES comprobante_compra (id) ON DELETE CASCADE,
  CONSTRAINT fk_compra_linea_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Ajustes y transferencias entre almacenes (los movimientos que no vienen de una compra o una venta).
CREATE TABLE documento_inventario (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  empresa_id         BIGINT       NOT NULL,
  tipo               VARCHAR(14)  NOT NULL,
  fecha              DATE         NOT NULL,
  almacen_id         BIGINT       NOT NULL,
  almacen_destino_id BIGINT,
  operacion          CHAR(2)      NOT NULL,
  sentido            CHAR(1)      NOT NULL,
  observacion        VARCHAR(300),
  anulado            BOOLEAN      NOT NULL DEFAULT FALSE,
  motivo_anulacion   VARCHAR(300),
  version            BIGINT       NOT NULL DEFAULT 0,
  creado_en          DATETIME(6)  NOT NULL,
  actualizado_en     DATETIME(6)  NOT NULL,
  creado_por         BIGINT,
  actualizado_por    BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT ck_documento_destino CHECK (almacen_destino_id IS NULL OR almacen_destino_id <> almacen_id),
  CONSTRAINT fk_documento_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_documento_almacen FOREIGN KEY (almacen_id) REFERENCES almacen (id),
  CONSTRAINT fk_documento_destino FOREIGN KEY (almacen_destino_id) REFERENCES almacen (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE documento_inventario_linea (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  documento_id   BIGINT        NOT NULL,
  numero         INT           NOT NULL,
  producto_id    BIGINT        NOT NULL,
  cantidad       DECIMAL(14,4) NOT NULL,
  -- Solo en entradas por ajuste; las salidas salen al costo promedio.
  costo_unitario DECIMAL(18,6),
  PRIMARY KEY (id),
  CONSTRAINT uk_documento_linea UNIQUE (documento_id, numero),
  CONSTRAINT ck_documento_linea_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_documento_linea_documento FOREIGN KEY (documento_id) REFERENCES documento_inventario (id) ON DELETE CASCADE,
  CONSTRAINT fk_documento_linea_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Saldo actual de cada producto en cada almacén. Se bloquea la fila (SELECT ... FOR UPDATE) al mover stock.
CREATE TABLE stock (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT        NOT NULL,
  producto_id     BIGINT        NOT NULL,
  almacen_id      BIGINT        NOT NULL,
  cantidad        DECIMAL(14,4) NOT NULL,
  costo_promedio  DECIMAL(18,6) NOT NULL,
  valor           DECIMAL(20,6) NOT NULL,
  version         BIGINT        NOT NULL DEFAULT 0,
  creado_en       DATETIME(6)   NOT NULL,
  actualizado_en  DATETIME(6)   NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_stock UNIQUE (empresa_id, producto_id, almacen_id),
  CONSTRAINT ck_stock_no_negativo CHECK (cantidad >= 0 AND valor >= 0),
  CONSTRAINT fk_stock_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_stock_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
  CONSTRAINT fk_stock_almacen FOREIGN KEY (almacen_id) REFERENCES almacen (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Kardex: cada entrada y salida con el saldo que dejó. Las anuladas se conservan para la auditoría.
CREATE TABLE movimiento_inventario (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id           BIGINT        NOT NULL,
  producto_id          BIGINT        NOT NULL,
  almacen_id           BIGINT        NOT NULL,
  fecha                DATE          NOT NULL,
  operacion            CHAR(2)       NOT NULL COMMENT 'Tabla 12 de SUNAT',
  sentido              CHAR(1)       NOT NULL COMMENT 'E entrada, S salida',
  cantidad             DECIMAL(14,4) NOT NULL,
  costo_unitario       DECIMAL(18,6) NOT NULL,
  valor                DECIMAL(20,6) NOT NULL,
  saldo_cantidad       DECIMAL(14,4) NOT NULL,
  saldo_costo_promedio DECIMAL(18,6) NOT NULL,
  saldo_valor          DECIMAL(20,6) NOT NULL,
  origen               VARCHAR(14)   NOT NULL,
  origen_id            BIGINT        NOT NULL,
  referencia           VARCHAR(60)   NOT NULL,
  -- En una transferencia, el movimiento del otro almacén.
  contraparte_id       BIGINT,
  anulado              BOOLEAN       NOT NULL DEFAULT FALSE,
  version              BIGINT        NOT NULL DEFAULT 0,
  creado_en            DATETIME(6)   NOT NULL,
  actualizado_en       DATETIME(6)   NOT NULL,
  creado_por           BIGINT,
  actualizado_por      BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_movimiento_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_movimiento_producto FOREIGN KEY (producto_id) REFERENCES producto (id),
  CONSTRAINT fk_movimiento_almacen FOREIGN KEY (almacen_id) REFERENCES almacen (id),
  CONSTRAINT fk_movimiento_contraparte FOREIGN KEY (contraparte_id) REFERENCES movimiento_inventario (id),
  INDEX ix_movimiento_kardex (empresa_id, producto_id, almacen_id, anulado, fecha, id),
  INDEX ix_movimiento_origen (empresa_id, origen, origen_id),
  INDEX ix_movimiento_fecha (empresa_id, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Meses cerrados: no se aceptan movimientos con fecha en ellos.
CREATE TABLE periodo_inventario (
  id              BIGINT      NOT NULL AUTO_INCREMENT,
  empresa_id      BIGINT      NOT NULL,
  anio            INT         NOT NULL,
  mes             INT         NOT NULL,
  cerrado         BOOLEAN     NOT NULL,
  cerrado_por     BIGINT,
  cerrado_en      DATETIME(6),
  reabierto_por   BIGINT,
  reabierto_en    DATETIME(6),
  version         BIGINT      NOT NULL DEFAULT 0,
  creado_en       DATETIME(6) NOT NULL,
  actualizado_en  DATETIME(6) NOT NULL,
  creado_por      BIGINT,
  actualizado_por BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_periodo UNIQUE (empresa_id, anio, mes),
  CONSTRAINT ck_periodo_mes CHECK (mes BETWEEN 1 AND 12),
  CONSTRAINT fk_periodo_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
