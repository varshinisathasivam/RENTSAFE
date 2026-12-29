import type { Property, PropertyStatus } from '../types';

export type PropertySortOption = 'default' | 'price_asc' | 'price_desc' | 'newest';

export interface PropertyFilters {
  search: string;
  status: 'ALL' | PropertyStatus;
  type: 'ALL' | Property['type'];
  city: string;
  minPrice: string;
  maxPrice: string;
  sort: PropertySortOption;
}

export const DEFAULT_PROPERTY_FILTERS: PropertyFilters = {
  search: '',
  status: 'ALL',
  type: 'ALL',
  city: 'ALL',
  minPrice: '',
  maxPrice: '',
  sort: 'default',
};

export const VALID_PROPERTY_STATUSES: ReadonlyArray<PropertyStatus> = [
  'Available',
  'Occupied',
  'Maintenance',
  'Inactive',
];

export const VALID_PROPERTY_TYPES: ReadonlyArray<Property['type']> = [
  'Apartment',
  'House',
  'Condo',
  'Townhouse',
  'Studio',
];

export const VALID_SORT_OPTIONS: ReadonlyArray<PropertySortOption> = [
  'default',
  'price_asc',
  'price_desc',
  'newest',
];

export const PROPERTY_SORT_LABELS: Record<PropertySortOption, string> = {
  default: 'Recommended / Default',
  price_asc: 'Price: Low to High',
  price_desc: 'Price: High to Low',
  newest: 'Newest First',
};

function parsePriceParam(raw: string | null): string {
  if (!raw) return '';
  const trimmed = raw.trim();
  if (!trimmed) return '';
  const num = Number(trimmed);
  if (!Number.isFinite(num) || num < 0) return '';
  return String(num);
}

export function parsePropertyFiltersFromSearchParams(params: URLSearchParams): PropertyFilters {
  const rawSearch = (params.get('q') ?? '').trim();
  const rawStatus = params.get('status') ?? '';
  const rawType = params.get('type') ?? '';
  const rawCity = (params.get('city') ?? '').trim();
  const rawSort = params.get('sort') ?? '';

  const status: PropertyFilters['status'] = VALID_PROPERTY_STATUSES.includes(
    rawStatus as PropertyStatus
  )
    ? (rawStatus as PropertyStatus)
    : 'ALL';

  const type: PropertyFilters['type'] = VALID_PROPERTY_TYPES.includes(rawType as Property['type'])
    ? (rawType as Property['type'])
    : 'ALL';

  const sort: PropertySortOption = VALID_SORT_OPTIONS.includes(rawSort as PropertySortOption)
    ? (rawSort as PropertySortOption)
    : 'default';

  return {
    search: rawSearch,
    status,
    type,
    city: rawCity && rawCity.toUpperCase() !== 'ALL' ? rawCity : 'ALL',
    minPrice: parsePriceParam(params.get('minPrice')),
    maxPrice: parsePriceParam(params.get('maxPrice')),
    sort,
  };
}

export function buildPropertySearchParams(filters: PropertyFilters): URLSearchParams {
  const params = new URLSearchParams();
  const q = filters.search.trim();
  if (q) params.set('q', q);
  if (filters.status !== 'ALL' && VALID_PROPERTY_STATUSES.includes(filters.status)) {
    params.set('status', filters.status);
  }
  if (filters.type !== 'ALL' && VALID_PROPERTY_TYPES.includes(filters.type)) {
    params.set('type', filters.type);
  }
  if (filters.city && filters.city !== 'ALL') {
    params.set('city', filters.city.trim());
  }
  const min = parsePriceParam(filters.minPrice);
  if (min) params.set('minPrice', min);
  const max = parsePriceParam(filters.maxPrice);
  if (max) params.set('maxPrice', max);
  if (filters.sort !== 'default' && VALID_SORT_OPTIONS.includes(filters.sort)) {
    params.set('sort', filters.sort);
  }
  return params;
}

export function hasActivePropertyFilters(filters: PropertyFilters): boolean {
  return (
    Boolean(filters.search.trim()) ||
    filters.status !== 'ALL' ||
    filters.type !== 'ALL' ||
    filters.city !== 'ALL' ||
    Boolean(parsePriceParam(filters.minPrice)) ||
    Boolean(parsePriceParam(filters.maxPrice)) ||
    filters.sort !== 'default'
  );
}

export function getAvailablePropertyCities(properties: Property[]): string[] {
  const unique = new Set<string>();
  for (const prop of properties) {
    const city = prop.city.trim();
    if (city) unique.add(city);
  }
  return Array.from(unique).sort((a, b) => a.localeCompare(b));
}

export function filterAndSortProperties(
  properties: Property[],
  filters: PropertyFilters
): Property[] {
  const q = filters.search.trim().toLowerCase();
  const cityTarget = filters.city === 'ALL' ? '' : filters.city.trim().toLowerCase();
  const minPrice = filters.minPrice ? Number(filters.minPrice) : null;
  const maxPrice = filters.maxPrice ? Number(filters.maxPrice) : null;

  const filtered = properties.filter((p) => {
    const matchesQuery =
      !q ||
      p.name.toLowerCase().includes(q) ||
      p.address.toLowerCase().includes(q) ||
      p.city.toLowerCase().includes(q);
    const matchesStatus = filters.status === 'ALL' || p.status === filters.status;
    const matchesType = filters.type === 'ALL' || p.type === filters.type;
    const matchesCity = !cityTarget || p.city.trim().toLowerCase() === cityTarget;
    const matchesMin =
      minPrice === null || !Number.isFinite(minPrice) || p.monthlyRentDefault >= minPrice;
    const matchesMax =
      maxPrice === null || !Number.isFinite(maxPrice) || p.monthlyRentDefault <= maxPrice;
    return matchesQuery && matchesStatus && matchesType && matchesCity && matchesMin && matchesMax;
  });

  if (filters.sort === 'default') {
    return [...filtered];
  }

  const sorted = [...filtered];
  if (filters.sort === 'price_asc') {
    sorted.sort((a, b) => a.monthlyRentDefault - b.monthlyRentDefault || a.id.localeCompare(b.id));
  } else if (filters.sort === 'price_desc') {
    sorted.sort((a, b) => b.monthlyRentDefault - a.monthlyRentDefault || a.id.localeCompare(b.id));
  } else if (filters.sort === 'newest') {
    sorted.sort((a, b) => {
      const timeA = Date.parse(a.createdAt) || 0;
      const timeB = Date.parse(b.createdAt) || 0;
      return timeB - timeA || a.id.localeCompare(b.id);
    });
  }
  return sorted;
}
