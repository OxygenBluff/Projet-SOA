import { HttpErrorResponse } from '@angular/common/http';

/** Error text from the backend's standard error body, or a fallback. */
export function apiMessage(e: unknown, fallback: string): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return 'The service cannot be reached.';
    return e.error?.errorMessage ?? fallback;
  }
  return fallback;
}

const REASONS: Record<string, string> = {
  UNKNOWN_TICKET: 'This ticket does not exist.',
  EXPIRED: 'The ticket has expired.',
  REVOKED: 'The ticket was revoked.',
  WRONG_USER: 'This ticket belongs to another user.',
  WRONG_RESOURCE: 'This ticket is for a different experiment.',
  MISSING_PERMISSION: 'The ticket does not include this permission.',
  CLEARANCE_TOO_LOW: 'Your clearance level does not allow these permissions.',
  INVALID_IDENTITY_TOKEN: 'Your session is no longer valid. Sign in again.',
};

export function reasonText(reason?: string): string {
  return (reason && REASONS[reason]) || 'Access was not granted.';
}

/** Escapes text placed inside the SOAP envelope. */
export function esc(s: string): string {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

export function short(id: unknown): string {
  return String(id ?? '').slice(0, 8);
}

export function fmtDate(v?: string | number): string {
  if (v === undefined || v === null || v === '') return '';
  const d = new Date(v);
  return isNaN(d.getTime()) ? String(v) : d.toLocaleString();
}

export function fmtRemaining(ms: number): string {
  const s = Math.max(0, Math.floor(ms / 1000));
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;
}

export function download(blob: Blob, name: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  a.click();
  URL.revokeObjectURL(url);
}
