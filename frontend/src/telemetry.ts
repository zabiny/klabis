import {getWebInstrumentations, initializeFaro} from '@grafana/faro-web-sdk';
import {TracingInstrumentation} from '@grafana/faro-web-tracing';

const faroUrl = import.meta.env.VITE_FARO_URL
    ?? (import.meta.env.DEV ? 'http://localhost:12347/collect' : undefined);

export function initTelemetry(): void {
    if (!faroUrl) {
        return;
    }
    initializeFaro({
        url: faroUrl,
        app: {
            name: 'klabis-web',
            version: '1.0.0',
            environment: import.meta.env.MODE,
        },
        instrumentations: [
            ...getWebInstrumentations(),
            new TracingInstrumentation(),
        ],
    });
}
