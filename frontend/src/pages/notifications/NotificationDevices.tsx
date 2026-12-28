import {type ReactElement, useState} from 'react';
import type {HalEnvelope} from '../../api';
import {halResource} from '../../api/halResource';
import type {components} from '../../api/klabisApi';
import {Alert, Badge, Button, Card, ListItem} from '../../components/UI';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';
import {
    base64UrlToBytes,
    toRegisterDeviceRequest,
    unsubscribeCurrentDevice,
} from '../../pwa/pushSubscription';
import {setRegisteredEndpoint} from '../../pwa/pushSubscriptionStore';
import {getServiceWorkerRegistration} from '../../pwa/registerServiceWorker';
import {formatDateTime} from '../../utils/dateUtils';
import {type BrowserNotificationState, useDeviceNotificationState} from './useDeviceNotificationState';

type NotificationSettings = components['schemas']['EntityModelNotificationSettings'];
type Device = NonNullable<NotificationSettings['devices']>[number];
type Severity = 'info' | 'warning' | 'success' | 'error';
type Feedback = {severity: Severity; text: string} | null;

const BROWSER_STATE_MESSAGES: Record<Exclude<BrowserNotificationState, 'loading' | 'ready'>, {text: string; severity: Severity}> = {
    unsupported: {text: labels.notifications.stateUnsupported, severity: 'warning'},
    'ios-needs-install': {text: labels.notifications.stateIosNeedsInstall, severity: 'info'},
    denied: {text: labels.notifications.stateDenied, severity: 'warning'},
};

export const NotificationDevices = ({settings: resourceData}: {settings: NotificationSettings & HalEnvelope}): ReactElement => {
    const devices = resourceData.devices ?? [];
    const {state, browserEndpoint, refresh} = useDeviceNotificationState();
    const [feedback, setFeedback] = useState<Feedback>(null);
    const {mutate, isPending} = useAuthorizedMutation({method: 'POST'});
    const {mutate: mutateRemove, isPending: isRemoving} = useAuthorizedMutation({method: 'DELETE'});

    const currentDevice = browserEndpoint ? devices.find(device => device.endpoint === browserEndpoint) : undefined;
    const removeTarget = (device: Device) => halResource(device).template('removeNotificationDevice')?.href;
    const currentRemoveTarget = currentDevice && removeTarget(currentDevice);
    const pageResource = halResource(resourceData);
    const registerTarget = pageResource.template('registerNotificationDevice')?.href;
    const sendTestTarget = pageResource.template('sendTestNotification')?.href;

    const handleSendTest = () => {
        if (!sendTestTarget) {
            return;
        }
        setFeedback(null);
        mutate({url: sendTestTarget}, {
            onSuccess: () => setFeedback({severity: 'success', text: labels.notifications.sendTestSuccess}),
            onError: () => setFeedback({severity: 'error', text: labels.notifications.sendTestFailed}),
        });
    };

    const handleRemove = (url: string, isCurrent: boolean) => {
        setFeedback(null);
        mutateRemove({url}, {
            onSuccess: async () => {
                if (isCurrent) {
                    await unsubscribeCurrentDevice();
                    refresh();
                }
            },
            onError: () => setFeedback({
                severity: 'error',
                text: isCurrent ? labels.notifications.disableFailed : labels.notifications.removeFailed,
            }),
        });
    };

    const enableFailed = () => setFeedback({severity: 'error', text: labels.notifications.enableFailed});

    const handleEnable = async () => {
        setFeedback(null);
        try {
            if (await Notification.requestPermission() !== 'granted') {
                setFeedback(BROWSER_STATE_MESSAGES.denied);
                refresh();
                return;
            }
            const registration = await getServiceWorkerRegistration();
            if (!registration || !resourceData.vapidPublicKey) {
                throw new Error('Push subscription is not available');
            }
            const subscription = await registration.pushManager.subscribe({
                userVisibleOnly: true,
                applicationServerKey: base64UrlToBytes(resourceData.vapidPublicKey),
            });
            if (!registerTarget) {
                throw new Error('Missing registration target');
            }
            mutate({url: registerTarget, data: toRegisterDeviceRequest(subscription)}, {
                onSuccess: () => {
                    setRegisteredEndpoint(subscription.endpoint);
                    refresh();
                },
                onError: enableFailed,
            });
        } catch {
            enableFailed();
        }
    };

    const stateMessage = state === 'loading' ? null
        : state === 'ready' ? (currentDevice
            ? {text: labels.notifications.stateOn, severity: 'success' as const}
            : {text: labels.notifications.stateOff, severity: 'info' as const})
            : BROWSER_STATE_MESSAGES[state];

    return (
        <div className="flex flex-col gap-3">
            {stateMessage && <Alert severity={stateMessage.severity}>{stateMessage.text}</Alert>}
            {feedback && <Alert severity={feedback.severity}>{feedback.text}</Alert>}

            {((state === 'ready' && !currentDevice && registerTarget) || currentRemoveTarget || sendTestTarget) && (
                <div className="flex flex-wrap gap-2">
                    {state === 'ready' && !currentDevice && registerTarget && (
                        <Button onClick={handleEnable} disabled={isPending}>
                            {labels.notifications.enableOnThisDevice}
                        </Button>
                    )}
                    {currentRemoveTarget && (
                        <Button variant="secondary" onClick={() => handleRemove(currentRemoveTarget, true)} disabled={isRemoving}>
                            {labels.notifications.disableOnThisDevice}
                        </Button>
                    )}
                    {sendTestTarget && (
                        <Button variant="secondary" onClick={handleSendTest} disabled={isPending}>
                            {labels.notifications.sendTest}
                        </Button>
                    )}
                </div>
            )}

            <div className="flex flex-col gap-3">
                <h2 className="text-lg font-semibold text-text lg:text-lg">{labels.notifications.devicesHeading}</h2>
                {devices.length === 0 ? (
                    <p className="text-sm">{labels.notifications.noDevices}</p>
                ) : (
                    <Card className="divide-y divide-border">
                        {devices.map(device => {
                            const isCurrent = device === currentDevice;
                            const target = isCurrent ? undefined : removeTarget(device);
                            return (
                                <div key={device.id} className="px-4 py-3">
                                    <ListItem
                                        title={device.description}
                                        meta={device.enabledAt && `${labels.notifications.enabledAt}: ${formatDateTime(device.enabledAt)}`}
                                        trailing={(isCurrent || target) && (
                                            <>
                                                {isCurrent && <Badge variant="success">{labels.notifications.currentDevice}</Badge>}
                                                {target && (
                                                    <Button variant="secondary" size="sm" disabled={isRemoving}
                                                            onClick={() => handleRemove(target, false)}>
                                                        {labels.notifications.removeDevice}
                                                    </Button>
                                                )}
                                            </>
                                        )}
                                    />
                                </div>
                            );
                        })}
                    </Card>
                )}
            </div>
        </div>
    );
};
