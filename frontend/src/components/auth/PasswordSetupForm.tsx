import {CircleCheck} from 'lucide-react';
import { useState, useMemo, type FormEvent } from 'react';
import { Button, Card, Alert } from '../UI';
import { PasswordField } from './PasswordField';
import { PasswordStrengthIndicator } from './PasswordStrengthIndicator';
import {labels} from '../../localization';
import {buildPasswordRequirements} from './passwordRequirements';

export interface PasswordSetupFormProps {
    onSubmit: (data: { password: string; passwordConfirmation: string }) => void;
    isSubmitting: boolean;
    serverError: string | null;
    serverFieldErrors?: Record<string, string>;
    onClearServerError: () => void;
    onClearServerFieldError?: (field: string) => void;
    showSuccess: boolean;
}

interface FormData {
    password: string;
    passwordConfirmation: string;
}

interface ValidationErrors {
    password?: string;
    passwordConfirmation?: string;
}

export const PasswordSetupForm = ({
    onSubmit,
    isSubmitting,
    serverError,
    serverFieldErrors,
    onClearServerError,
    onClearServerFieldError,
    showSuccess,
}: PasswordSetupFormProps) => {
    const [formData, setFormData] = useState<FormData>({
        password: '',
        passwordConfirmation: '',
    });
    const [errors, setErrors] = useState<ValidationErrors>({});

    const requirements = useMemo(() => buildPasswordRequirements(formData.password), [formData.password]);

    const validateForm = (): boolean => {
        const newErrors: ValidationErrors = {};

        const allMet = requirements.every((req) => req.met);
        if (!allMet) {
            newErrors.password = labels.validation.passwordRequirements;
        }

        if (formData.password !== formData.passwordConfirmation) {
            newErrors.passwordConfirmation = labels.validation.passwordsMismatch;
        }

        setErrors(newErrors);
        return Object.keys(newErrors).length === 0;
    };

    const handleSubmit = (e: FormEvent) => {
        e.preventDefault();

        if (!validateForm()) {
            return;
        }

        onSubmit({ password: formData.password, passwordConfirmation: formData.passwordConfirmation });
    };

    const updateField = (field: keyof FormData, value: string) => {
        setFormData((prev) => ({ ...prev, [field]: value }));
        onClearServerFieldError?.(field);
        if (errors[field]) {
            setErrors((prev) => ({ ...prev, [field]: undefined }));
        }
    };

    if (showSuccess) {
        return (
            <Card className="p-6 text-center">
                <div className="mb-4 flex justify-center">
                    <div className="w-16 h-16 bg-success-subtle rounded-full flex items-center justify-center">
                        <CircleCheck className="w-8 h-8 text-success" aria-hidden="true"/>
                    </div>
                </div>
                <h2 className="mb-2 text-xl font-semibold text-text lg:text-xl">
                    {labels.ui.passwordSetSuccess}
                </h2>
                <p className="mx-auto text-sm">
                    {labels.ui.passwordSetSuccessDescription}
                </p>
            </Card>
        );
    }

    const allRequirementsMet = requirements.every((req) => req.met);
    const passwordsMatch = formData.password === formData.passwordConfirmation && formData.passwordConfirmation.length > 0;

    return (
        <Card className="p-6">
            <div className="mb-6">
                <h2 className="mb-2 text-xl font-semibold text-text lg:text-xl">
                    Nastavení hesla
                </h2>
                <p className="mx-auto text-sm">
                    Zadejte své nové heslo pro aktivaci účtu.
                </p>
            </div>

            {serverError && (
                <Alert severity="error" className="mb-6" onClose={onClearServerError}>
                    {serverError}
                </Alert>
            )}

            <form onSubmit={handleSubmit} className="space-y-6">
                <PasswordField
                    name="password"
                    label="Nové heslo"
                    value={formData.password}
                    onChange={(value) => updateField('password', value)}
                    error={errors.password ?? serverFieldErrors?.password}
                    required
                    placeholder="Zadejte nové heslo"
                    autoComplete="new-password"
                />

                {formData.password && (
                    <PasswordStrengthIndicator requirements={requirements} />
                )}

                <PasswordField
                    name="passwordConfirmation"
                    label="Potvrzení hesla"
                    value={formData.passwordConfirmation}
                    onChange={(value) => updateField('passwordConfirmation', value)}
                    error={errors.passwordConfirmation ?? serverFieldErrors?.passwordConfirmation}
                    required
                    placeholder="Zadejte heslo znovu"
                    autoComplete="new-password"
                />

                {passwordsMatch && allRequirementsMet && (
                    <Alert severity="success">
                        ✓ Hesla jsou shodná a splňují všechny požadavky
                    </Alert>
                )}

                <Button
                    type="submit"
                    fullWidth
                    loading={isSubmitting}
                    disabled={!allRequirementsMet || !passwordsMatch}
                >
                    {labels.buttons.setPassword}
                </Button>
            </form>
        </Card>
    );
};

PasswordSetupForm.displayName = 'PasswordSetupForm';
