import {
  getCountries,
  getCountryCallingCode,
  isValidPhoneNumber,
  parsePhoneNumberFromString,
  type CountryCode,
} from 'libphonenumber-js';

export interface CountryOption {
  code: CountryCode;
  name: string;
  callingCode: string; // e.g. "+91"
  flag: string;
}

export const DEFAULT_COUNTRY_CODE: CountryCode = 'IN';

const FALLBACK_REGION_NAMES: Record<string, string> = {
  AC: 'Ascension Island',
  TA: 'Tristan da Cunha',
  XK: 'Kosovo',
};

const regionDisplayNames =
  typeof Intl !== 'undefined' && typeof Intl.DisplayNames === 'function'
    ? new Intl.DisplayNames(['en'], { type: 'region' })
    : null;

export function countryCodeToFlag(iso2: string): string {
  return iso2
    .toUpperCase()
    .replace(/./g, (char) => String.fromCodePoint(127397 + char.charCodeAt(0)));
}

function getCountryName(code: CountryCode): string {
  try {
    const resolved = regionDisplayNames?.of(code);
    if (resolved && resolved !== code) return resolved;
  } catch {
    // ignore and use fallback
  }
  return FALLBACK_REGION_NAMES[code] || code;
}

export const ALL_COUNTRIES: CountryOption[] = getCountries()
  .map((code) => ({
    code,
    name: getCountryName(code),
    callingCode: `+${getCountryCallingCode(code)}`,
    flag: countryCodeToFlag(code),
  }))
  .sort((a, b) => a.name.localeCompare(b.name));

export function getCountryByCode(code?: string): CountryOption {
  const upper = (code || DEFAULT_COUNTRY_CODE).toUpperCase();
  return (
    ALL_COUNTRIES.find((c) => c.code === upper) ||
    ALL_COUNTRIES.find((c) => c.code === DEFAULT_COUNTRY_CODE) ||
    ALL_COUNTRIES[0]
  );
}

export function filterCountries(query: string): CountryOption[] {
  const q = query.trim().toLowerCase();
  if (!q) return ALL_COUNTRIES;
  const qDigits = q.replace(/^\+/, '');
  return ALL_COUNTRIES.filter((c) => {
    const codeDigits = c.callingCode.replace(/^\+/, '');
    return (
      c.name.toLowerCase().includes(q) ||
      c.callingCode.toLowerCase().includes(q) ||
      (qDigits.length > 0 && codeDigits.startsWith(qDigits)) ||
      c.flag.includes(query.trim()) ||
      c.code.toLowerCase() === q
    );
  });
}

export function validatePhoneForCountry(
  phone: string,
  countryCode: CountryCode
): { valid: boolean; error?: string; formattedNational?: string } {
  const trimmed = phone.trim();
  if (!trimmed) {
    return { valid: false, error: 'Phone number is required.' };
  }
  if (!/^[+\d\s().-]+$/.test(trimmed)) {
    return { valid: false, error: 'Phone number contains invalid characters.' };
  }
  const valid = isValidPhoneNumber(trimmed, countryCode);
  if (!valid) {
    const country = getCountryByCode(countryCode);
    return {
      valid: false,
      error: `Enter a valid phone number for ${country.name} (${country.callingCode}).`,
    };
  }
  const parsed = parsePhoneNumberFromString(trimmed, countryCode);
  return {
    valid: true,
    formattedNational: parsed ? parsed.formatNational() : trimmed,
  };
}
