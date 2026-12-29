import type {Config} from 'tailwindcss'
import tailwindForms from '@tailwindcss/forms'
import tailwindTypography from '@tailwindcss/typography'
import plugin from 'tailwindcss/plugin'

const config: Config = {
    content: [
        "./index.html",
        "./src/**/*.{js,ts,jsx,tsx}",
    ],
    darkMode: 'class',
    theme: {
        extend: {
            colors: {
                bg: {
                    DEFAULT: 'var(--bg)',
                },
                surface: {
                    DEFAULT: 'var(--surface)',
                    sunken: 'var(--surface-sunken)',
                    hover: 'var(--surface-hover)',
                },
                text: {
                    DEFAULT: 'var(--text)',
                    muted: 'var(--text-muted)',
                },
                border: {
                    DEFAULT: 'var(--border)',
                    strong: 'var(--border-strong)',
                },
                brand: {
                    DEFAULT: 'var(--brand)',
                },
                primary: {
                    DEFAULT: 'var(--primary)',
                    hover: 'var(--primary-hover)',
                    subtle: 'var(--primary-subtle)',
                    'subtle-text': 'var(--primary-subtle-text)',
                },
                'on-primary': {
                    DEFAULT: 'var(--on-primary)',
                },
                link: {
                    DEFAULT: 'var(--link)',
                },
                'focus-ring': {
                    DEFAULT: 'var(--focus-ring)',
                },
                overlay: {
                    DEFAULT: 'var(--overlay)',
                },
                success: {
                    DEFAULT: 'var(--success)',
                    subtle: 'var(--success-subtle)',
                },
                warning: {
                    DEFAULT: 'var(--warning)',
                    subtle: 'var(--warning-subtle)',
                },
                danger: {
                    DEFAULT: 'var(--danger)',
                    subtle: 'var(--danger-subtle)',
                },
                'on-danger': {
                    DEFAULT: 'var(--on-danger)',
                },
                info: {
                    DEFAULT: 'var(--info)',
                    subtle: 'var(--info-subtle)',
                },
            },
            fontFamily: {
                sans: ['var(--font-sans)'],
            },
            borderRadius: {
                'sm': 'var(--radius-sm)',
                'md': 'var(--radius-md)',
                'lg': 'var(--radius-lg)',
                'xl': 'var(--radius-xl)',
                'full': 'var(--radius-full)',
            },
            boxShadow: {
                'sm': 'var(--shadow-sm)',
                'md': 'var(--shadow-md)',
                'lg': 'var(--shadow-lg)',
            },
            width: {
                'control-sm': 'var(--control-sm)',
                'control-md': 'var(--control-md)',
                'control-lg': 'var(--control-lg)',
            },
            height: {
                'control-sm': 'var(--control-sm)',
                'control-md': 'var(--control-md)',
                'control-lg': 'var(--control-lg)',
            },
            minHeight: {
                'control-sm': 'var(--control-sm)',
                'control-md': 'var(--control-md)',
                'control-lg': 'var(--control-lg)',
            },
            transitionDuration: {
                'fast': '150ms',
                'base': '200ms',
                'slow': '300ms',
            },
            keyframes: {
                'fade-in': {
                    '0%': { opacity: '0' },
                    '100%': { opacity: '1' },
                },
                'slide-up': {
                    '0%': { transform: 'translateY(1rem)', opacity: '0' },
                    '100%': { transform: 'translateY(0)', opacity: '1' },
                },
                'slide-down': {
                    '0%': { transform: 'translateY(-1rem)', opacity: '0' },
                    '100%': { transform: 'translateY(0)', opacity: '1' },
                },
                'scale-in': {
                    '0%': { transform: 'scale(0.95)', opacity: '0' },
                    '100%': { transform: 'scale(1)', opacity: '1' },
                },
                'bounce-gentle': {
                    '0%, 100%': { transform: 'translateY(0)' },
                    '50%': { transform: 'translateY(-4px)' },
                },
                'shake': {
                    '0%, 100%': { transform: 'translateX(0)' },
                    '25%': { transform: 'translateX(-3px)' },
                    '75%': { transform: 'translateX(3px)' },
                },
                'shimmer': {
                    '0%': { backgroundPosition: '-1000px 0' },
                    '100%': { backgroundPosition: '1000px 0' },
                },
                'spin-slow': {
                    '0%': { transform: 'rotate(0deg)' },
                    '100%': { transform: 'rotate(360deg)' },
                },
            },
            animation: {
                'fade-in': 'fade-in 200ms ease-out',
                'slide-up': 'slide-up 300ms cubic-bezier(0.4, 0, 0.2, 1)',
                'slide-down': 'slide-down 300ms cubic-bezier(0.4, 0, 0.2, 1)',
                'scale-in': 'scale-in 300ms cubic-bezier(0.4, 0, 0.2, 1)',
                'bounce-gentle': 'bounce-gentle 400ms ease-in-out',
                'shake': 'shake 300ms ease-in-out',
                'shimmer': 'shimmer 2s infinite',
                'spin-slow': 'spin-slow 2s linear infinite',
            },
        },
    },
    plugins: [
        tailwindForms,
        tailwindTypography,
        // Tabular numerals for amounts, dates and registration numbers
        plugin(({addUtilities}) => addUtilities({'.num': {fontVariantNumeric: 'tabular-nums'}})),
    ],
}

export default config
