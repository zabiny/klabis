import '@testing-library/jest-dom';
import {beforeEach, vi} from 'vitest';

// Global ResizeObserver mock
window.ResizeObserver = vi.fn().mockImplementation(() => ({
    observe: vi.fn(),
    unobserve: vi.fn(),
    disconnect: vi.fn(),
}))

// jsdom does not implement scrollIntoView
Element.prototype.scrollIntoView = vi.fn();

// jsdom does not implement modal dialogs. Like a browser: showModal() focuses the autofocus or first
// focusable element and Escape fires a cancelable `cancel`. Returning focus on close is left to the app.
const escapeListeners = new WeakMap<HTMLDialogElement, (event: KeyboardEvent) => void>();

HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute('open', '');
    const target = this.querySelector<HTMLElement>('[autofocus]')
        ?? this.querySelector<HTMLElement>('button:not([disabled]), [href], input:not([disabled]), select, textarea, [tabindex]');
    target?.focus();

    const onEscape = (event: KeyboardEvent) => {
        if (event.key !== 'Escape' || event.defaultPrevented) return;
        if (this.dispatchEvent(new Event('cancel', {cancelable: true}))) this.close();
    };
    escapeListeners.set(this, onEscape);
    window.addEventListener('keydown', onEscape);
};

HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    const onEscape = escapeListeners.get(this);
    if (onEscape) window.removeEventListener('keydown', onEscape);
    if (!this.open) return;
    this.removeAttribute('open');
    // Queued, not synchronous, as in a browser.
    queueMicrotask(() => this.dispatchEvent(new Event('close')));
};

// Global matchMedia mock (defaults to desktop)
Object.defineProperty(window, 'matchMedia', {
    writable: true,
    value: vi.fn().mockImplementation((query: string) => ({
        matches: false,
        media: query,
        onchange: null,
        addListener: vi.fn(),
        removeListener: vi.fn(),
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
        dispatchEvent: vi.fn(),
    })),
});

vi.mock('./api/klabisUserManager', () => {
    const mockUserManager = {
        getUser: vi.fn().mockReturnValue(null),
        events: {
            addUserLoaded: vi.fn(),
            addUserUnloaded: vi.fn(),
            addAccessTokenExpired: vi.fn(),
            addSilentRenewError: vi.fn(),
            addUserSignedOut: vi.fn(),
        },
        signinSilent: vi.fn().mockResolvedValue(null),
    };

    return {
        klabisAuthUserManager: mockUserManager,
        silentRenewRetry: vi.fn().mockResolvedValue(undefined),
        createUserManager: vi.fn(() => mockUserManager),
        authConfig: {
            authority: '/',
            client_id: 'klabis-web',
            redirect_uri: '/auth/callback',
            post_logout_redirect_uri: '/oauth/logout',
            response_type: 'code',
            scope: 'openid profile email'
        }
    };
});

beforeEach(() => {
    vi.clearAllMocks();
});
