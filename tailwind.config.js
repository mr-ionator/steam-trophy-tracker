/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  darkMode: 'media',
  theme: {
    extend: {
      colors: {
        steam: {
          bg: '#1b2838',
          panel: '#16202d',
          card: '#22303f',
          accent: '#66c0f4',
          gold: '#e5c15a',
        },
      },
    },
  },
  plugins: [],
};
