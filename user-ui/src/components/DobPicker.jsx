import { useMemo } from 'react';

const MONTHS = [
    { value: '01', label: 'January' },
    { value: '02', label: 'February' },
    { value: '03', label: 'March' },
    { value: '04', label: 'April' },
    { value: '05', label: 'May' },
    { value: '06', label: 'June' },
    { value: '07', label: 'July' },
    { value: '08', label: 'August' },
    { value: '09', label: 'September' },
    { value: '10', label: 'October' },
    { value: '11', label: 'November' },
    { value: '12', label: 'December' },
];

export default function DobPicker({ value, onChange, hasError, errorId, labelledBy }) {
    const today = new Date();
    const currentYear = today.getFullYear();

    // Split "YYYY-MM-DD" into parts
    const [year = '', month = '', day = ''] = (value || '').split('-');

    // Generate years from currentYear down to 1920
    const years = useMemo(() => {
        const list = [];
        for (let y = currentYear; y >= 1920; y -= 1) {
            list.push(String(y));
        }
        return list;
    }, [currentYear]);

    // Calculate valid days in the selected month & year (handles leap years!)
    const daysInMonth = useMemo(() => {
        if (!year || !month) return 31;
        return new Date(Number(year), Number(month), 0).getDate();
    }, [year, month]);

    const days = useMemo(() => {
        const list = [];
        for (let d = 1; d <= daysInMonth; d += 1) {
            list.push(String(d).padStart(2, '0'));
        }
        return list;
    }, [daysInMonth]);

    const handlePartChange = (part, nextVal) => {
        const nextYear = part === 'year' ? nextVal : year;
        const nextMonth = part === 'month' ? nextVal : month;
        let nextDay = part === 'day' ? nextVal : day;

        // Clamp day if user switches from e.g. Jan 31 to Feb
        if (nextYear && nextMonth && nextDay) {
            const maxDay = new Date(Number(nextYear), Number(nextMonth), 0).getDate();
            if (Number(nextDay) > maxDay) {
                nextDay = String(maxDay).padStart(2, '0');
            }
        }

        if (nextYear || nextMonth || nextDay) {
            onChange(`${nextYear}-${nextMonth}-${nextDay}`);
        } else {
            onChange('');
        }
    };

    return (
        <div className="dob-grid" role="group" aria-labelledby={labelledBy} aria-required="true">
            <select
                aria-label="Birth Year"
                value={year}
                onChange={(e) => handlePartChange('year', e.target.value)}
                className={hasError ? 'input-error' : ''}
                aria-invalid={Boolean(hasError)}
                aria-describedby={hasError ? errorId : undefined}
            >
                <option value="">Year</option>
                {years.map((y) => (
                    <option key={y} value={y}>
                        {y}
                    </option>
                ))}
            </select>

            <select
                aria-label="Birth Month"
                value={month}
                onChange={(e) => handlePartChange('month', e.target.value)}
                className={hasError ? 'input-error' : ''}
                aria-invalid={Boolean(hasError)}
                aria-describedby={hasError ? errorId : undefined}
            >
                <option value="">Month</option>
                {MONTHS.map((m) => (
                    <option key={m.value} value={m.value}>
                        {m.label}
                    </option>
                ))}
            </select>

            <select
                aria-label="Birth Day"
                value={day}
                onChange={(e) => handlePartChange('day', e.target.value)}
                className={hasError ? 'input-error' : ''}
                aria-invalid={Boolean(hasError)}
                aria-describedby={hasError ? errorId : undefined}
            >
                <option value="">Day</option>
                {days.map((d) => (
                    <option key={d} value={d}>
                        {d}
                    </option>
                ))}
            </select>
        </div>
    );
}
