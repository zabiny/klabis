import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import tseslint from 'typescript-eslint'
import {globalIgnores} from 'eslint/config'

export default tseslint.config([
    globalIgnores(['dist', '.features-gen', 'playwright-report', 'test-results']),
    {
        files: ['**/*.{ts,tsx}'],
        extends: [
            js.configs.recommended,
            tseslint.configs.recommended,
            reactHooks.configs['recommended-latest'],
            reactRefresh.configs.vite,
        ],
        languageOptions: {
            ecmaVersion: 2020,
            globals: globals.browser,
        },
    },
    {
        files: ['src/components/HalNavigator2/**/*.{ts,tsx}'],
        rules: {
            'no-restricted-imports': ['error', {
                patterns: [{
                    group: [
                        '**/pages/**',
                        '**/auth/**',
                        '**/dashboard/**',
                        '**/events/**',
                        '**/finance/**',
                        '**/groups/**',
                        '**/legal-guardians/**',
                        '**/members/**',
                        '**/membership-fees/**',
                        '**/notifications/**',
                        '**/sync/**',
                        '**/tags/**',
                        '**/time-travel/**',
                    ],
                    message: 'HalNavigator2 is the generic HAL+FORMS framework: take field behaviour from the template, not from feature code.',
                }],
            }],
        },
    },
])
