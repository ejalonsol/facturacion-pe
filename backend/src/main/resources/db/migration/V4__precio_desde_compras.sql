-- El precio de venta deja de escribirse en el maestro de productos: lo fija cada compra con el margen
-- de la empresa (precio de compra con IGV + margen; 40 % por defecto), y se puede cambiar al comprar.
-- Mientras un producto no tenga compras, no tiene precio.
ALTER TABLE producto
  MODIFY precio_venta DECIMAL(20,10) NULL COMMENT 'Con IGV; lo fija la compra';

ALTER TABLE empresa
  ADD COLUMN margen_venta DECIMAL(6,2) NOT NULL DEFAULT 40.00
    COMMENT 'Porcentaje sobre el precio de compra con IGV para proponer el precio de venta' AFTER cuenta_detracciones,
  ADD CONSTRAINT ck_empresa_margen CHECK (margen_venta BETWEEN 0 AND 1000);
