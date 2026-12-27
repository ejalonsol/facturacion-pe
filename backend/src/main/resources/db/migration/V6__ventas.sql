-- Fase 5: ventas. Comprobantes (factura, boleta, notas de crédito y débito), cotizaciones, envío por
-- correo y logo de la empresa para el PDF.
-- Precisión: importes DECIMAL(14,2), cantidades DECIMAL(14,4), precios y valores unitarios DECIMAL(20,10).

-- Días hacia atrás que admite la fecha de emisión (se revisa con el plazo vigente de SUNAT en la fase 7).
ALTER TABLE empresa
  ADD COLUMN dias_emision_atrasada INT NOT NULL DEFAULT 3,
  ADD CONSTRAINT ck_empresa_dias_emision CHECK (dias_emision_atrasada BETWEEN 0 AND 30);

-- Logo para el PDF: tabla aparte para no leer el binario cada vez que se carga la empresa.
CREATE TABLE empresa_logo (
  empresa_id      BIGINT       NOT NULL,
  tipo_mime       VARCHAR(50)  NOT NULL,
  tamano_bytes    INT          NOT NULL,
  sha256          CHAR(64)     NOT NULL,
  contenido       MEDIUMBLOB   NOT NULL,
  actualizado_en  DATETIME(6)  NOT NULL,
  PRIMARY KEY (empresa_id),
  CONSTRAINT ck_logo_tamano CHECK (tamano_bytes BETWEEN 1 AND 2097152),
  CONSTRAINT fk_logo_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comprobante_venta (
  id                     BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id             BIGINT        NOT NULL,
  tipo_comprobante       CHAR(2)       NOT NULL,
  serie                  CHAR(4)       NOT NULL,
  -- Se asigna al emitir, con la fila de la serie bloqueada. No hay borradores: la cotización hace ese papel.
  numero                 INT           NOT NULL,
  estado                 VARCHAR(10)   NOT NULL,
  fecha_emision          DATE          NOT NULL,
  -- Copia del cliente: el comprobante no cambia si luego se edita el cliente. Sin cliente_id: cliente varios.
  cliente_id             BIGINT,
  cliente_tipo_documento CHAR(1),
  cliente_documento      VARCHAR(15),
  cliente_nombre         VARCHAR(200)  NOT NULL,
  cliente_direccion      VARCHAR(300),
  cliente_email          VARCHAR(150),
  moneda                 CHAR(3)       NOT NULL,
  tipo_cambio            DECIMAL(10,3) NOT NULL,
  almacen_id             BIGINT,
  forma_pago             VARCHAR(8)    NOT NULL,
  op_gravadas            DECIMAL(14,2) NOT NULL,
  op_exoneradas          DECIMAL(14,2) NOT NULL,
  op_inafectas           DECIMAL(14,2) NOT NULL,
  op_exportacion         DECIMAL(14,2) NOT NULL,
  total_igv              DECIMAL(14,2) NOT NULL,
  total                  DECIMAL(14,2) NOT NULL,
  -- Detracción (SPOT): monto en soles, sin céntimos.
  detraccion_codigo      CHAR(3),
  detraccion_porcentaje  DECIMAL(5,2),
  detraccion_monto       DECIMAL(14,2),
  detraccion_cuenta      VARCHAR(20),
  -- Lo que el cliente debe pagar a la empresa: el total menos la detracción.
  monto_neto             DECIMAL(14,2) NOT NULL,
  -- Notas: el comprobante que modifican, el motivo y su sustento. Un motivo por catálogo (09 crédito,
  -- 10 débito), porque sus códigos se repiten.
  referencia_id          BIGINT,
  motivo_credito         CHAR(2),
  motivo_debito          CHAR(2),
  sustento               VARCHAR(250),
  cotizacion_id          BIGINT,
  observacion            VARCHAR(300),
  motivo_anulacion       VARCHAR(300),
  anulado_en             DATETIME(6),
  anulado_por            BIGINT,
  version                BIGINT        NOT NULL DEFAULT 0,
  -- Sin borradores, creado_en y creado_por son la fecha y hora de emisión y quien emitió.
  creado_en              DATETIME(6)   NOT NULL,
  actualizado_en         DATETIME(6)   NOT NULL,
  creado_por             BIGINT,
  actualizado_por        BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_venta_numero UNIQUE (empresa_id, tipo_comprobante, serie, numero),
  CONSTRAINT ck_venta_tipo_cambio CHECK (tipo_cambio > 0),
  CONSTRAINT ck_venta_numero CHECK (numero BETWEEN 1 AND 99999999),
  CONSTRAINT fk_venta_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_venta_cliente FOREIGN KEY (cliente_id) REFERENCES cliente (id),
  CONSTRAINT fk_venta_almacen FOREIGN KEY (almacen_id) REFERENCES almacen (id),
  CONSTRAINT fk_venta_referencia FOREIGN KEY (referencia_id) REFERENCES comprobante_venta (id),
  INDEX ix_venta_fecha (empresa_id, fecha_emision),
  INDEX ix_venta_referencia (referencia_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comprobante_venta_linea (
  id               BIGINT         NOT NULL AUTO_INCREMENT,
  comprobante_id   BIGINT         NOT NULL,
  numero           INT            NOT NULL,
  -- Sin producto: una línea de concepto (descuento, interés) en una nota.
  producto_id      BIGINT,
  -- En una nota, la línea del comprobante que modifica (para las devoluciones por ítem).
  linea_origen     INT,
  codigo           VARCHAR(30),
  descripcion      VARCHAR(250)   NOT NULL,
  unidad           CHAR(3)        NOT NULL,
  afectacion       CHAR(2)        NOT NULL,
  controla_stock   BOOLEAN        NOT NULL,
  detraccion       CHAR(3),
  cantidad         DECIMAL(14,4)  NOT NULL,
  -- Con IGV, como lo cobra la empresa.
  precio_unitario  DECIMAL(20,10) NOT NULL,
  valor_unitario   DECIMAL(20,10) NOT NULL,
  valor_venta      DECIMAL(14,2)  NOT NULL,
  igv              DECIMAL(14,2)  NOT NULL,
  importe          DECIMAL(14,2)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_venta_linea UNIQUE (comprobante_id, numero),
  CONSTRAINT ck_venta_linea_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_venta_linea FOREIGN KEY (comprobante_id) REFERENCES comprobante_venta (id) ON DELETE CASCADE,
  CONSTRAINT fk_venta_linea_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comprobante_venta_cuota (
  id                 BIGINT        NOT NULL AUTO_INCREMENT,
  comprobante_id     BIGINT        NOT NULL,
  numero             INT           NOT NULL,
  monto              DECIMAL(14,2) NOT NULL,
  fecha_vencimiento  DATE          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_venta_cuota UNIQUE (comprobante_id, numero),
  CONSTRAINT ck_venta_cuota_monto CHECK (monto > 0),
  CONSTRAINT fk_venta_cuota FOREIGN KEY (comprobante_id) REFERENCES comprobante_venta (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE cotizacion (
  id                     BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id             BIGINT        NOT NULL,
  fecha                  DATE          NOT NULL,
  valida_hasta           DATE          NOT NULL,
  cliente_id             BIGINT,
  cliente_tipo_documento CHAR(1),
  cliente_documento      VARCHAR(15),
  cliente_nombre         VARCHAR(200)  NOT NULL,
  cliente_direccion      VARCHAR(300),
  cliente_email          VARCHAR(150),
  moneda                 CHAR(3)       NOT NULL,
  op_gravadas            DECIMAL(14,2) NOT NULL,
  op_exoneradas          DECIMAL(14,2) NOT NULL,
  op_inafectas           DECIMAL(14,2) NOT NULL,
  op_exportacion         DECIMAL(14,2) NOT NULL,
  total_igv              DECIMAL(14,2) NOT NULL,
  total                  DECIMAL(14,2) NOT NULL,
  estado                 VARCHAR(10)   NOT NULL,
  comprobante_id         BIGINT,
  observacion            VARCHAR(300),
  version                BIGINT        NOT NULL DEFAULT 0,
  creado_en              DATETIME(6)   NOT NULL,
  actualizado_en         DATETIME(6)   NOT NULL,
  creado_por             BIGINT,
  actualizado_por        BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT ck_cotizacion_validez CHECK (valida_hasta >= fecha),
  CONSTRAINT fk_cotizacion_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_cotizacion_cliente FOREIGN KEY (cliente_id) REFERENCES cliente (id),
  CONSTRAINT fk_cotizacion_comprobante FOREIGN KEY (comprobante_id) REFERENCES comprobante_venta (id),
  INDEX ix_cotizacion_fecha (empresa_id, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE comprobante_venta
  ADD CONSTRAINT fk_venta_cotizacion FOREIGN KEY (cotizacion_id) REFERENCES cotizacion (id);

CREATE TABLE cotizacion_linea (
  id               BIGINT         NOT NULL AUTO_INCREMENT,
  cotizacion_id    BIGINT         NOT NULL,
  numero           INT            NOT NULL,
  producto_id      BIGINT,
  codigo           VARCHAR(30),
  descripcion      VARCHAR(250)   NOT NULL,
  unidad           CHAR(3)        NOT NULL,
  afectacion       CHAR(2)        NOT NULL,
  controla_stock   BOOLEAN        NOT NULL,
  detraccion       CHAR(3),
  cantidad         DECIMAL(14,4)  NOT NULL,
  precio_unitario  DECIMAL(20,10) NOT NULL,
  valor_unitario   DECIMAL(20,10) NOT NULL,
  valor_venta      DECIMAL(14,2)  NOT NULL,
  igv              DECIMAL(14,2)  NOT NULL,
  importe          DECIMAL(14,2)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_cotizacion_linea UNIQUE (cotizacion_id, numero),
  CONSTRAINT fk_cotizacion_linea FOREIGN KEY (cotizacion_id) REFERENCES cotizacion (id) ON DELETE CASCADE,
  CONSTRAINT fk_cotizacion_linea_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Envío del comprobante por correo: se intenta después del commit; si falla, queda con el error para reenviarlo.
CREATE TABLE envio_correo (
  id               BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id       BIGINT        NOT NULL,
  comprobante_id   BIGINT        NOT NULL,
  destinatario     VARCHAR(150)  NOT NULL,
  estado           VARCHAR(10)   NOT NULL,
  intentos         INT           NOT NULL DEFAULT 0,
  ultimo_error     VARCHAR(500),
  enviado_en       DATETIME(6),
  version          BIGINT        NOT NULL DEFAULT 0,
  creado_en        DATETIME(6)   NOT NULL,
  actualizado_en   DATETIME(6)   NOT NULL,
  creado_por       BIGINT,
  actualizado_por  BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT fk_envio_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  CONSTRAINT fk_envio_comprobante FOREIGN KEY (comprobante_id) REFERENCES comprobante_venta (id),
  INDEX ix_envio_comprobante (comprobante_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
