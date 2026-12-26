export function serializeCsv(headers, rows) {
    const escapeCell = (value) => {
        let text = value === null || value === undefined ? '' : String(value);
        if (['=', '+', '-', '@'].includes(text.trimStart()[0])) text = `'${text}`;
        return `"${text.replace(/"/g, '""')}"`;
    };

    return `\uFEFF${[headers, ...rows].map((row) => row.map(escapeCell).join(',')).join('\r\n')}\r\n`;
}

export function downloadCsv(filename, headers, rows) {
    const blob = new Blob([serializeCsv(headers, rows)], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    link.style.display = 'none';
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 0);
}