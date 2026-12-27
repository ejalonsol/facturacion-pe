-- Fase 6: cobros, pagos e informes.
-- Cuentas por cobrar y por pagar (una por comprobante, con sus vencimientos y abonos), cobros y pagos
-- aplicados a esas cuentas, y lo que las compras necesitaban para ello: forma de pago, vencimiento y el
-- tipo de documento del proveedor (para el Registro de Compras 8.1).

-- --- Compras --------------------------------------------------------------------------------------

ALTER TABLE comprobante_compra
  ADD COLUMN proveedor_tipo_documento CHAR(1),
  ADD COLUMN forma_pago               VARCHAR(8) NOT NULL DEFAULT 'CONTADO',
  ADD COLUMN fecha_vencimiento        DATE;

-- Las compras ya registradas quedan al contado: vencen en su fecha de emisión.
UPDATE comprobante_compra c JOIN proveedor p ON p.id = c.proveedor_id
   SET c.proveedor_tipo_documento = p.tipo_documento, c.fecha_vencimiento = c.fecha_emision;

ALTER TABLE comprobante_compra
  MODIFY proveedor_tipo_documento CHAR(1) NOT NULL,
  MODIFY fecha_vencimiento        DATE    NOT NULL,
  ADD CONSTRAINT ck_compra_vencimiento CHECK (fecha_vencimiento >= fecha_emision);

-- --- Cuentas por cobrar y por pagar ----------------------------------------------------------------

-- Una por comprobante: factura, boleta o nota de débito (por cobrar); comprobante de compra (por pagar).
-- importe: lo que se debe (en una venta con detracción, el neto). abonado: cobros, pagos y notas de
-- crédito vigentes. Una nota de crédito mayor que el saldo deja la cuenta con saldo a favor (negativo).
CREATE TABLE cuenta (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id              BIGINT        NOT NULL,
  tipo                    VARCHAR(7)    NOT NULL,
  -- El comprobante de venta o de compra que la originó.
  origen_id               BIGINT        NOT NULL,
  tipo_comprobante        CHAR(2)       NOT NULL,
  referencia              VARCHAR(20)   NOT NULL,
  -- Copia del cliente o proveedor. Sin tercero_id: clientes varios.
  tercero_id              BIGINT,
  tercero_tipo_documento  CHAR(1),
  tercero_documento       VARCHAR(20),
  tercero_nombre          VARCHAR(200)  NOT NULL,
  moneda                  CHAR(3)       NOT NULL,
  fecha_emision           DATE          NOT NULL,
  importe                 DECIMAL(14,2) NOT NULL,
  abonado                 DECIMAL(14,2) NOT NULL DEFAULT 0,
  estado                  VARCHAR(8)    NOT NULL,
  version                 BIGINT        NOT NULL DEFAULT 0,
  creado_en               DATETIME(6)   NOT NULL,
  actualizado_en          DATETIME(6)   NOT NULL,
  creado_por              BIGINT,
  actualizado_por         BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_cuenta_origen UNIQUE (empresa_id, tipo, origen_id),
  CONSTRAINT ck_cuenta_tipo CHECK (tipo IN ('COBRAR', 'PAGAR')),
  CONSTRAINT ck_cuenta_importe CHECK (importe > 0),
  CONSTRAINT fk_cuenta_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  INDEX ix_cuenta_tercero (empresa_id, tipo, tercero_documento),
  INDEX ix_cuenta_fecha (empresa_id, tipo, fecha_emision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Cuándo vence cada parte: una sola al contado, una por cuota en una venta al crédito.
CREATE TABLE cuenta_vencimiento (
  id         BIGINT        NOT NULL AUTO_INCREMENT,
  cuenta_id  BIGINT        NOT NULL,
  numero     INT           NOT NULL,
  fecha      DATE          NOT NULL,
  monto      DECIMAL(14,2) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_cuenta_vencimiento UNIQUE (cuenta_id, numero),
  CONSTRAINT ck_cuenta_vencimiento_monto CHECK (monto > 0),
  CONSTRAINT fk_cuenta_vencimiento FOREIGN KEY (cuenta_id) REFERENCES cuenta (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Lo que reduce la cuenta: un cobro, un pago o una nota de crédito (origen_id es su id).
-- Anular el cobro, el pago o la nota borra su abono.
CREATE TABLE cuenta_abono (
  id         BIGINT        NOT NULL AUTO_INCREMENT,
  cuenta_id  BIGINT        NOT NULL,
  tipo       VARCHAR(12)   NOT NULL,
  origen_id  BIGINT        NOT NULL,
  fecha      DATE          NOT NULL,
  monto      DECIMAL(14,2) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_cuenta_abono UNIQUE (cuenta_id, tipo, origen_id),
  CONSTRAINT ck_cuenta_abono_monto CHECK (monto > 0),
  CONSTRAINT fk_cuenta_abono FOREIGN KEY (cuenta_id) REFERENCES cuenta (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --- Cobros y pagos ---------------------------------------------------------------------------------

-- Un cobro (de un cliente) o un pago (a un proveedor), en una moneda, aplicado a una o varias cuentas.
CREATE TABLE operacion_tesoreria (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  empresa_id        BIGINT        NOT NULL,
  tipo              VARCHAR(6)    NOT NULL,
  fecha             DATE          NOT NULL,
  tercero_documento VARCHAR(20),
  tercero_nombre    VARCHAR(200)  NOT NULL,
  moneda            CHAR(3)       NOT NULL,
  -- Catálogo 59 de SUNAT.
  medio             CHAR(3)       NOT NULL,
  numero_operacion  VARCHAR(40),
  observacion       VARCHAR(300),
  total             DECIMAL(14,2) NOT NULL,
  -- Registrado junto con su comprobante (venta o compra al contado): se anula con él.
  inmediata         BOOLEAN       NOT NULL DEFAULT FALSE,
  estado            VARCHAR(10)   NOT NULL,
  motivo_anulacion  VARCHAR(300),
  version           BIGINT        NOT NULL DEFAULT 0,
  creado_en         DATETIME(6)   NOT NULL,
  actualizado_en    DATETIME(6)   NOT NULL,
  creado_por        BIGINT,
  actualizado_por   BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT ck_operacion_tipo CHECK (tipo IN ('COBRO', 'PAGO')),
  CONSTRAINT ck_operacion_total CHECK (total > 0),
  CONSTRAINT fk_operacion_empresa FOREIGN KEY (empresa_id) REFERENCES empresa (id),
  INDEX ix_operacion_fecha (empresa_id, tipo, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE operacion_aplicacion (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  operacion_id  BIGINT        NOT NULL,
  numero        INT           NOT NULL,
  cuenta_id     BIGINT        NOT NULL,
  referencia    VARCHAR(20)   NOT NULL,
  monto         DECIMAL(14,2) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_operacion_aplicacion UNIQUE (operacion_id, cuenta_id),
  CONSTRAINT ck_operacion_aplicacion_monto CHECK (monto > 0),
  CONSTRAINT fk_operacion_aplicacion FOREIGN KEY (operacion_id) REFERENCES operacion_tesoreria (id) ON DELETE CASCADE,
  CONSTRAINT fk_operacion_aplicacion_cuenta FOREIGN KEY (cuenta_id) REFERENCES cuenta (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- --- Lo ya registrado pasa a ser cuentas -------------------------------------------------------------

-- Compras vigentes: por pagar, al contado.
INSERT INTO cuenta (empresa_id, tipo, origen_id, tipo_comprobante, referencia, tercero_id, tercero_tipo_documento,
                    tercero_documento, tercero_nombre, moneda, fecha_emision, importe, abonado, estado,
                    creado_en, actualizado_en)
SELECT empresa_id, 'PAGAR', id, tipo_comprobante, CONCAT(serie, '-', LPAD(numero, 8, '0')), proveedor_id,
       proveedor_tipo_documento, proveedor_documento, proveedor_nombre, moneda, fecha_emision, total, 0, 'VIGENTE',
       NOW(6), NOW(6)
  FROM comprobante_compra WHERE estado = 'REGISTRADA';

-- Facturas, boletas y notas de débito vigentes: por cobrar, por el neto (sin la detracción).
INSERT INTO cuenta (empresa_id, tipo, origen_id, tipo_comprobante, referencia, tercero_id, tercero_tipo_documento,
                    tercero_documento, tercero_nombre, moneda, fecha_emision, importe, abonado, estado,
                    creado_en, actualizado_en)
SELECT empresa_id, 'COBRAR', id, tipo_comprobante, CONCAT(serie, '-', LPAD(numero, 8, '0')), cliente_id,
       cliente_tipo_documento, cliente_documento, cliente_nombre, moneda, fecha_emision, monto_neto, 0, 'VIGENTE',
       NOW(6), NOW(6)
  FROM comprobante_venta WHERE estado = 'EMITIDO' AND tipo_comprobante IN ('01', '03', '08');

-- Vencimientos: las cuotas de una venta al crédito; si no, uno solo en la fecha de vencimiento o de emisión.
INSERT INTO cuenta_vencimiento (cuenta_id, numero, fecha, monto)
SELECT c.id, q.numero, q.fecha_vencimiento, q.monto
  FROM cuenta c JOIN comprobante_venta_cuota q ON q.comprobante_id = c.origen_id
 WHERE c.tipo = 'COBRAR';

INSERT INTO cuenta_vencimiento (cuenta_id, numero, fecha, monto)
SELECT c.id, 1, c.fecha_emision, c.importe
  FROM cuenta c
 WHERE c.tipo = 'COBRAR' AND NOT EXISTS (SELECT 1 FROM cuenta_vencimiento v WHERE v.cuenta_id = c.id);

INSERT INTO cuenta_vencimiento (cuenta_id, numero, fecha, monto)
SELECT c.id, 1, k.fecha_vencimiento, c.importe
  FROM cuenta c JOIN comprobante_compra k ON k.id = c.origen_id
 WHERE c.tipo = 'PAGAR';

-- Notas de crédito vigentes: abonan la cuenta del comprobante que modifican.
INSERT INTO cuenta_abono (cuenta_id, tipo, origen_id, fecha, monto)
SELECT c.id, 'NOTA_CREDITO', n.id, n.fecha_emision, n.total
  FROM comprobante_venta n JOIN cuenta c ON c.tipo = 'COBRAR' AND c.origen_id = n.referencia_id
 WHERE n.tipo_comprobante = '07' AND n.estado = 'EMITIDO';

UPDATE cuenta c SET c.abonado = (SELECT COALESCE(SUM(a.monto), 0) FROM cuenta_abono a WHERE a.cuenta_id = c.id);
