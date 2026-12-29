import { act, fireEvent, render, screen } from '@testing-library/react';
import { createMemoryRouter, RouterProvider, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthProvider } from '../context/AuthContext';
import { ThemeProvider } from '../context/ThemeContext';
import { MOCK_PROPERTIES } from '../data/mockProperties';
import { PropertiesPage } from '../pages/PropertiesPage';
import {
  buildPropertySearchParams,
  DEFAULT_PROPERTY_FILTERS,
  filterAndSortProperties,
  parsePropertyFiltersFromSearchParams,
} from '../utils/propertyFilters';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPropertiesAt(initialEntry: string) {
  const router = createMemoryRouter(
    [
      {
        path: '/properties',
        element: (
          <>
            <PropertiesPage />
            <LocationProbe />
          </>
        ),
      },
    ],
    { initialEntries: [initialEntry] }
  );

  render(
    <ThemeProvider>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </ThemeProvider>
  );

  return router;
}

function getRenderedPropertyTitles(): string[] {
  return screen.getAllByRole('heading', { level: 3 }).map((el) => el.textContent?.trim() ?? '');
}

describe('propertyFilters utilities', () => {
  it('sorts by price ascending, descending, and newest without mutating input', () => {
    const snapshot = MOCK_PROPERTIES.map((p) => p.id);

    const asc = filterAndSortProperties(MOCK_PROPERTIES, {
      ...DEFAULT_PROPERTY_FILTERS,
      sort: 'price_asc',
    });
    expect(asc.map((p) => p.monthlyRentDefault)).toEqual([1550, 2250, 2650, 2900]);

    const desc = filterAndSortProperties(MOCK_PROPERTIES, {
      ...DEFAULT_PROPERTY_FILTERS,
      sort: 'price_desc',
    });
    expect(desc.map((p) => p.monthlyRentDefault)).toEqual([2900, 2650, 2250, 1550]);

    const newest = filterAndSortProperties(MOCK_PROPERTIES, {
      ...DEFAULT_PROPERTY_FILTERS,
      sort: 'newest',
    });
    expect(newest.map((p) => p.id)).toEqual(['prop-4', 'prop-3', 'prop-2', 'prop-1']);

    // Original order untouched
    expect(MOCK_PROPERTIES.map((p) => p.id)).toEqual(snapshot);
  });

  it('combines multiple filters together with sorting', () => {
    const result = filterAndSortProperties(MOCK_PROPERTIES, {
      ...DEFAULT_PROPERTY_FILTERS,
      status: 'Occupied',
      minPrice: '2000',
      maxPrice: '2700',
      sort: 'price_desc',
    });
    expect(result.map((p) => p.name)).toEqual(['Harborview Lofts', 'Oakwood Residences']);
  });

  it('handles invalid query parameters safely and omits defaults when building URLs', () => {
    const parsed = parsePropertyFiltersFromSearchParams(
      new URLSearchParams('status=Bogus&type=Castle&sort=rating_desc&minPrice=-50&maxPrice=abc&city=ALL')
    );
    expect(parsed).toEqual(DEFAULT_PROPERTY_FILTERS);

    const built = buildPropertySearchParams({
      search: '  Oak  ',
      status: 'Occupied',
      type: 'ALL',
      city: 'Austin',
      minPrice: '1500',
      maxPrice: '',
      sort: 'price_asc',
    });
    expect(built.toString()).toBe('q=Oak&status=Occupied&city=Austin&minPrice=1500&sort=price_asc');
  });
});

describe('PropertiesPage URL-based filter persistence and navigation', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('loads filters and sort from a shared URL and keeps sorting when filters change', () => {
    renderPropertiesAt('/properties?status=Occupied&sort=price_desc');
    expect(getRenderedPropertyTitles()).toEqual(['Harborview Lofts', 'Oakwood Residences']);

    fireEvent.change(screen.getByLabelText('Filter by status'), { target: { value: 'ALL' } });
    expect(getRenderedPropertyTitles()).toEqual([
      'Maple Grove Townhouse',
      'Harborview Lofts',
      'Oakwood Residences',
      'Cedar Park Studio',
    ]);
    expect(screen.getByTestId('location-search').textContent).toBe('?sort=price_desc');
  });

  it('updates URL on filter/sort changes, supports Back/Forward, and clears filters', async () => {
    const router = renderPropertiesAt('/properties');

    fireEvent.change(screen.getByLabelText('Sort properties'), { target: { value: 'price_asc' } });
    expect(screen.getByTestId('location-search').textContent).toBe('?sort=price_asc');
    expect(getRenderedPropertyTitles()[0]).toBe('Cedar Park Studio');

    fireEvent.change(screen.getByLabelText('Filter by city'), { target: { value: 'Austin' } });
    expect(screen.getByTestId('location-search').textContent).toBe('?city=Austin&sort=price_asc');
    expect(getRenderedPropertyTitles()).toEqual(['Oakwood Residences']);

    // Browser Back restores previous state (sort=price_asc, all cities)
    await act(async () => {
      await router.navigate(-1);
    });
    expect(screen.getByTestId('location-search').textContent).toBe('?sort=price_asc');
    expect(getRenderedPropertyTitles().length).toBe(4);

    // Browser Forward restores city=Austin + sort=price_asc
    await act(async () => {
      await router.navigate(1);
    });
    expect(screen.getByTestId('location-search').textContent).toBe('?city=Austin&sort=price_asc');
    expect(getRenderedPropertyTitles()).toEqual(['Oakwood Residences']);

    // Clearing filters removes all query parameters
    fireEvent.click(screen.getByRole('button', { name: /clear filters/i }));
    expect(screen.getByTestId('location-search').textContent).toBe('');
    expect(getRenderedPropertyTitles().length).toBe(4);
  });

  it('ignores invalid URL parameters safely and shows EmptyState when no properties match', () => {
    renderPropertiesAt('/properties?status=Invalid&sort=weird&minPrice=99999');
    expect(screen.getByText('No matching properties')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /clear filters/i }).length).toBeGreaterThanOrEqual(1);
  });
});
