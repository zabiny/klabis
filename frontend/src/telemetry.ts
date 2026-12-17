import {getWebInstrumentations, initializeFaro} from '@grafana/faro-web-sdk';
import {TracingInstrumentation} from '@grafana/faro-web-tracing';

const FARO_COLLECT_URL = '/faro/collect';

export function initTelemetry(): void {
    initializeFaro({
        url: FARO_COLLECT_URL,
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
