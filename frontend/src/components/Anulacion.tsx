import { useState } from 'react'
import { Aviso } from './ui'

/** Anular con motivo: primero se pide confirmar, porque recalcula el inventario y no se deshace. */
export function Anulacion({ que, aviso, onAnular }: {
  /** «la compra», «el documento». */
  que: string
  aviso: string
  onAnular: (motivo: string) => Promise<unknown>
}) {
  const [abierta, setAbierta] = useState(false)
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  if (!abierta) {
    return (
      <div className="flex justify-end border-t border-borde pt-4">
        <button type="button" className="btn-sec text-peligro" onClick={() => setAbierta(true)}>Anular {que}</button>
      </div>
    )
  }
  const anular = async () => {
    setError(null)
    setEnviando(true)
    try {
      await onAnular(motivo.trim())
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setEnviando(false)
    }
  }
  return (
    <div className="space-y-3 border-t border-borde pt-4">
      <Aviso tipo="aviso">{aviso}</Aviso>
      {error && <Aviso>{error}</Aviso>}
      <label htmlFor="motivo_anulacion" className="block text-sm font-medium text-tenue">Motivo de la anulación</label>
      <textarea id="motivo_anulacion" className="campo min-h-[72px]" maxLength={300} value={motivo}
        onChange={(e) => setMotivo(e.target.value)} autoFocus />
      <div className="flex flex-wrap justify-end gap-2">
        <button type="button" className="btn-sec" onClick={() => setAbierta(false)}>No anular</button>
        <button type="button" className="btn-pri bg-peligro hover:bg-peligro/90" disabled={!motivo.trim() || enviando} onClick={anular}>
          {enviando ? 'Anulando…' : `Confirmar anulación`}
        </button>
      </div>
    </div>
  )
}
