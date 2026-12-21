/** @type {import('tailwindcss').Config} */
// Tema oscuro. Los componentes usan solo estos tokens semánticos, no colores sueltos,
// para poder ajustar la paleta en un único lugar.
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        fondo: '#0b0f14',      // fondo de la página
        panel: '#11161d',      // tarjetas, barra lateral, tablas
        'panel-2': '#18202a',  // campos, cabeceras de tabla, hover
        borde: '#25303d',
        texto: '#e6eaf0',
        tenue: '#8e9aad',      // texto secundario (contraste AA sobre fondo y panel)
        marca: {
          DEFAULT: '#10b981',  // acento: acciones principales y estado activo
          fuerte: '#34d399',
          suave: '#0f2a22',
        },
        aviso: { DEFAULT: '#f5b544', suave: '#2a2112' },
        peligro: { DEFAULT: '#f87171', suave: '#2b1416' },
        info: { DEFAULT: '#7cb4ff', suave: '#13203a' },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        panel: '0 1px 0 0 rgba(255,255,255,0.03) inset, 0 8px 24px -12px rgba(0,0,0,0.6)',
      },
    },
  },
  plugins: [],
}
