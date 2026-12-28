import type {FallbackProps} from 'react-error-boundary'
import {useEffect} from 'react'
import {Button} from './UI'
import {StatusScreen} from './UI/StatusScreen'

/**
 * ErrorFallback component
 * Displays when an unhandled error occurs in the application
 */
export default function ErrorFallback({
                                          error,
                                          resetErrorBoundary
                                      }: FallbackProps) {
    useEffect(() => {
        console.error('Unhandled application error', error)
    }, [error])

    return (
        <StatusScreen className="min-h-screen bg-bg">
            <h1 className="text-2xl font-bold text-text lg:text-2xl">
                Něco se pokazilo
            </h1>

            <p className="text-sm">
                Aplikace narazila na neočekávanou chybu. Prosím, zkuste to znovu nebo se vrátit později.
            </p>

            <div className="mt-2 flex w-full gap-3">
                <Button
                    onClick={resetErrorBoundary}
                    variant="primary"
                    size="md"
                    className="flex-1"
                >
                    Zkusit znovu
                </Button>
                <Button
                    onClick={() => window.location.href = '/'}
                    variant="secondary"
                    size="md"
                    className="flex-1"
                >
                    Domů
                </Button>
            </div>
        </StatusScreen>
    )
}
