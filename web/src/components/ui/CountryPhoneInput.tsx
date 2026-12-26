import { useEffect, useMemo, useRef, useState } from 'react';
import { ChevronDown, Search } from 'lucide-react';
import type { CountryCode } from 'libphonenumber-js';
import {
  DEFAULT_COUNTRY_CODE,
  filterCountries,
  getCountryByCode,
  type CountryOption,
} from '../../utils/phone';

interface CountryPhoneInputProps {
  label?: string;
  countryCode: CountryCode;
  phone: string;
  onCountryChange: (country: CountryOption) => void;
  onPhoneChange: (phone: string) => void;
  error?: string;
  required?: boolean;
  placeholder?: string;
  id?: string;
}

export function CountryPhoneInput({
  label = 'Phone Number',
  countryCode = DEFAULT_COUNTRY_CODE,
  phone,
  onCountryChange,
  onPhoneChange,
  error,
  required,
  placeholder = '98765 43210',
  id = 'phone-number-input',
}: CountryPhoneInputProps) {
  const [open, setOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const containerRef = useRef<HTMLDivElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);

  const selected = useMemo(() => getCountryByCode(countryCode), [countryCode]);
  const filtered = useMemo(() => filterCountries(searchQuery), [searchQuery]);

  useEffect(() => {
    if (!open) return;
    const handleOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', handleOutside);
    window.addEventListener('keydown', handleKey);
    const timer = setTimeout(() => searchInputRef.current?.focus(), 0);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      window.removeEventListener('keydown', handleKey);
      clearTimeout(timer);
    };
  }, [open]);

  const handleSelect = (option: CountryOption) => {
    onCountryChange(option);
    setOpen(false);
    setSearchQuery('');
  };

  return (
    <div ref={containerRef} className="relative w-full">
      {label && (
        <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-slate-700">
          {label}
          {required && <span className="ml-1 text-rose-600">*</span>}
        </label>
      )}

      <div className="flex items-stretch gap-2">
        <button
          type="button"
          onClick={() => setOpen((o) => !o)}
          aria-haspopup="listbox"
          aria-expanded={open}
          aria-label={`Select country calling code, current ${selected.name} ${selected.callingCode}`}
          className={`flex shrink-0 items-center gap-1.5 rounded-lg border bg-white px-3 py-2 text-sm text-slate-900 transition-colors hover:bg-slate-50 focus:outline-none focus:ring-2 cursor-pointer ${
            error
              ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-200'
              : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
          }`}
        >
          <span className="text-base leading-none" aria-hidden="true">
            {selected.flag}
          </span>
          <span className="font-medium text-slate-800">{selected.callingCode}</span>
          <ChevronDown className="h-3.5 w-3.5 text-slate-400" />
        </button>

        <input
          id={id}
          type="tel"
          value={phone}
          onChange={(e) => onPhoneChange(e.target.value)}
          placeholder={placeholder}
          required={required}
          className={`min-w-0 flex-1 rounded-lg border bg-white px-3.5 py-2 text-sm text-slate-900 placeholder:text-slate-400 transition-colors focus:outline-none focus:ring-2 ${
            error
              ? 'border-rose-400 focus:border-rose-500 focus:ring-rose-200'
              : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
          }`}
        />
      </div>

      {open && (
        <div
          className="absolute left-0 z-50 mt-1.5 w-full min-w-[260px] max-w-sm overflow-hidden rounded-xl border border-slate-200 bg-white shadow-lg"
          role="dialog"
          aria-label="Country selector"
        >
          <div className="border-b border-slate-200 bg-slate-50 p-2">
            <div className="relative">
              <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-slate-400" />
              <input
                ref={searchInputRef}
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search country, flag, or +code..."
                aria-label="Search country"
                className="w-full rounded-lg border border-slate-300 bg-white py-1.5 pl-8 pr-3 text-xs text-slate-900 placeholder:text-slate-400 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
              />
            </div>
          </div>

          <ul
            role="listbox"
            className="max-h-60 overflow-y-auto py-1 text-sm"
          >
            {filtered.length === 0 ? (
              <li className="px-3.5 py-3 text-center text-xs text-slate-500">
                No matching countries found.
              </li>
            ) : (
              filtered.map((c) => {
                const isSelected = c.code === selected.code;
                return (
                  <li key={c.code} role="option" aria-selected={isSelected}>
                    <button
                      type="button"
                      onClick={() => handleSelect(c)}
                      className={`flex w-full items-center justify-between gap-2 px-3.5 py-2 text-left text-xs transition-colors cursor-pointer ${
                        isSelected
                          ? 'bg-blue-50 font-semibold text-blue-800'
                          : 'text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-2">
                        <span className="text-base leading-none">{c.flag}</span>
                        <span className="truncate">{c.name}</span>
                      </span>
                      <span className="shrink-0 font-medium text-slate-500">
                        {c.callingCode}
                      </span>
                    </button>
                  </li>
                );
              })
            )}
          </ul>
        </div>
      )}

      {error && <p className="mt-1 text-xs text-rose-600">{error}</p>}
    </div>
  );
}
