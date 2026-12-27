import { Edit2, Eye, MapPin, Trash2 } from 'lucide-react';
import { Badge, Button, Card, statusTone } from './ui';
import type { Property } from '../types';
import { formatCurrency } from '../utils/formatters';

interface PropertyCardProps {
  property: Property;
  index: number;
  canManage: boolean;
  onView: (property: Property) => void;
  onEdit: (property: Property) => void;
  onDelete: (property: Property) => void;
}

export function PropertyCard({
  property,
  index,
  canManage,
  onView,
  onEdit,
  onDelete,
}: PropertyCardProps) {
  return (
    <div
      className="rs-prop-listing-enter h-full"
      style={{ animationDelay: `${Math.min(index, 8) * 55}ms` }}
    >
      <Card
        padding="none"
        className="rs-prop-listing-card group flex h-full flex-col overflow-hidden focus-within:ring-2 focus-within:ring-blue-500/40"
      >
        <div
          className="relative h-44 cursor-pointer overflow-hidden bg-slate-100"
          onClick={() => onView(property)}
          role="button"
          tabIndex={0}
          aria-label={`View details for ${property.name}`}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              onView(property);
            }
          }}
        >
          <img
            src={property.imageUrl}
            alt={property.name}
            className="rs-prop-listing-img h-full w-full object-cover"
          />
          <div className="absolute right-3 top-3">
            <Badge
              tone={statusTone(property.status)}
              className="rs-prop-badge shadow-xs"
            >
              {property.status}
            </Badge>
          </div>
        </div>

        <div className="flex flex-1 flex-col p-5">
          <div className="flex items-start justify-between gap-2">
            <div>
              <h3 className="text-base font-semibold text-slate-900 transition-colors duration-200 group-hover:text-blue-700">
                {property.name}
              </h3>
              <p className="rs-prop-location mt-1 flex items-center gap-1 text-xs text-slate-500">
                <MapPin className="h-3.5 w-3.5 shrink-0 transition-transform duration-200 group-hover:text-blue-700" />
                {property.address}, {property.city}, {property.state}
              </p>
            </div>
          </div>

          <p className="mt-3 line-clamp-2 text-xs leading-relaxed text-slate-600">
            {property.description || 'No description provided.'}
          </p>

          <div className="mt-4 grid grid-cols-3 gap-2 rounded-lg bg-slate-50 p-2.5 text-center text-xs">
            <div className="rs-prop-meta-tile rounded-md px-1 py-0.5">
              <span className="block text-slate-400">Rooms</span>
              <span className="font-semibold text-slate-800">{property.rooms}</span>
            </div>
            <div className="rs-prop-meta-tile rounded-md px-1 py-0.5">
              <span className="block text-slate-400">Available</span>
              <span className="font-semibold text-slate-800">
                {property.availableUnits}/{property.totalUnits}
              </span>
            </div>
            <div className="rs-prop-meta-tile rounded-md px-1 py-0.5">
              <span className="block text-slate-400">Rent</span>
              <span className="font-semibold text-slate-800">
                {formatCurrency(property.monthlyRentDefault)}
              </span>
            </div>
          </div>

          <div className="mt-4 flex items-center justify-end gap-2 border-t border-slate-100 pt-3">
            <Button
              size="sm"
              variant="ghost"
              icon={<Eye className="h-3.5 w-3.5" />}
              onClick={() => onView(property)}
            >
              Details
            </Button>
            {canManage && (
              <>
                <Button
                  size="sm"
                  variant="outline"
                  icon={<Edit2 className="h-3.5 w-3.5" />}
                  onClick={() => onEdit(property)}
                >
                  Edit
                </Button>
                <Button
                  size="sm"
                  variant="ghost"
                  className="text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                  icon={<Trash2 className="h-3.5 w-3.5" />}
                  onClick={() => onDelete(property)}
                >
                  Delete
                </Button>
              </>
            )}
          </div>
        </div>
      </Card>
    </div>
  );
}
