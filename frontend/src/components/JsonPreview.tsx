export function JsonPreview({data, label = "Data"}: { data?: unknown, label?: string }) {
    return <div><h2 className="text-sm font-semibold text-text lg:text-sm">{label}</h2>
        <pre className="overflow-x-auto rounded-md bg-surface-sunken p-3 text-xs">{JSON.stringify(data, null, 2)}</pre>
    </div>;
}