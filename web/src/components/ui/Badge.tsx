import React from 'react';

export type BadgeTone = 'blue' | 'green' | 'amber' | 'red' | 'slate' | 'indigo';

const TONE_MAP: Record<BadgeTone, string> = {
  blue: 'bg-blue-50 text-blue-700 border-blue-200',
  green: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  amber: 'bg-amber-50 text-amber-800 border-amber-200',
  red: 'bg-rose-50 text-rose-700 border-rose-200',
  slate: 'bg-slate-100 text-slate-700 border-slate-200',
  indigo: 'bg-indigo-50 text-indigo-700 border-indigo-200',
};

export function Badge({
  children,
  tone = 'slate',
  className = '',
}: {
  children: React.ReactNode;
  tone?: BadgeTone;
  className?: string;
}) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${TONE_MAP[tone]} ${className}`}
    >
      {children}
    </span>
  );
}

export function statusTone(status: string): BadgeTone {
  switch (status) {
    case 'Available':
    case 'Active':
    case 'Excellent':
    case 'Completed':
    case 'Acknowledged':
    case 'Accepted':
    case 'Approved':
    case 'Settled':
    case 'Signed':
    case 'Resolved':
    case 'Finalized':
      return 'green';
    case 'Occupied':
    case 'Submitted':
    case 'In Progress':
    case 'Good':
    case 'Proposed':
      return 'blue';
    case 'Pending':
    case 'Ending Soon':
    case 'Fair':
    case 'Maintenance':
    case 'Medium':
    case 'Pending Signature':
    case 'Pending Review':
    case 'Pending Tenant Review':
    case 'Owner Responded':
      return 'amber';
    case 'Damaged':
    case 'Rejected':
    case 'Changes Requested':
    case 'Disputed':
    case 'In Dispute':
    case 'Expired':
    case 'High':
    case 'Urgent':
      return 'red';
    default:
      return 'slate';
  }
}
