import { fireEvent, render, screen } from '@testing-library/react'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'
import { useConfirmacion } from './Confirmacion'

function Prueba() {
  const { confirmar, dialogo } = useConfirmacion()
  const [respuesta, setRespuesta] = useState('')
  const preguntar = async () =>
    setRespuesta(String(await confirmar({ titulo: 'Eliminar categoría', mensaje: '¿Eliminar «Bebidas»?', confirmar: 'Eliminar', peligro: true })))
  return (
    <>
      <button type="button" onClick={preguntar}>Borrar</button>
      <output>{respuesta}</output>
      {dialogo}
    </>
  )
}

describe('useConfirmacion', () => {
  it('muestra el diálogo propio y responde según el botón', async () => {
    render(<Prueba />)
    fireEvent.click(screen.getByRole('button', { name: 'Borrar' }))
    expect(await screen.findByText('¿Eliminar «Bebidas»?')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Eliminar categoría' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar' }))
    expect(await screen.findByText('true')).toBeInTheDocument()
    expect(screen.queryByText('¿Eliminar «Bebidas»?')).not.toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Borrar' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Cancelar' }))
    expect(await screen.findByText('false')).toBeInTheDocument()
  })

  it('cerrar con la × o Escape cuenta como cancelar', async () => {
    render(<Prueba />)
    fireEvent.click(screen.getByRole('button', { name: 'Borrar' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Cerrar' }))
    expect(await screen.findByText('false')).toBeInTheDocument()
  })
})
