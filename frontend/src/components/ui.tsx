import type {
  ButtonHTMLAttributes,
  InputHTMLAttributes,
  ReactNode,
  SelectHTMLAttributes,
  TextareaHTMLAttributes,
} from 'react'
import { Link } from 'react-router-dom'
import type { OrderStatus } from '../api/types'
import { STATUS_LABEL } from '../lib/format'

export function Card({
  children,
  className = '',
  padded = true,
}: {
  children: ReactNode
  className?: string
  padded?: boolean
}) {
  return (
    <div className={`rounded-2xl border border-line bg-paper ${padded ? 'p-6' : ''} ${className}`}>{children}</div>
  )
}

export function Container({
  children,
  className = '',
  width = 1320,
}: {
  children: ReactNode
  className?: string
  width?: number
}) {
  return (
    <main
      className={`animate-fade-up mx-auto w-full px-[clamp(16px,4vw,48px)] pt-7 pb-[72px] ${className}`}
      style={{ maxWidth: width }}
    >
      {children}
    </main>
  )
}

export function Breadcrumb({ items }: { items: { label: string; to?: string }[] }) {
  return (
    <nav aria-label="Você está em" className="mb-4 flex flex-wrap gap-2 text-[13px] text-faint">
      {items.map((item, index) => (
        <span key={item.label} className="flex gap-2">
          {index > 0 && <span>/</span>}
          {item.to ? (
            <Link to={item.to} className="hover:text-terra">
              {item.label}
            </Link>
          ) : (
            <span className="text-ink">{item.label}</span>
          )}
        </span>
      ))}
    </nav>
  )
}

export function PageTitle({ children, aside }: { children: ReactNode; aside?: ReactNode }) {
  return (
    <div className="mb-7 flex items-end justify-between gap-4">
      <h1 className="font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">{children}</h1>
      {aside}
    </div>
  )
}

export function Kicker({ children, className = '' }: { children: ReactNode; className?: string }) {
  return (
    <div className={`text-xs font-semibold tracking-[0.1em] text-terra uppercase ${className}`}>{children}</div>
  )
}

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'accent' | 'danger' | 'light'
  size?: 'md' | 'sm'
}

// Padding lives here (not in className): two padding utilities on one element are resolved by CSS order, not by string order.
const BUTTON_SIZES = {
  md: 'px-6 py-3.5 text-[15px]',
  sm: 'px-3.5 py-1.5 text-xs',
}

const BUTTON_STYLES = {
  primary: 'bg-ink text-cream',
  accent: 'bg-terra text-white font-semibold',
  secondary: 'border border-ink bg-transparent text-ink',
  light: 'bg-cream text-ink font-semibold',
  danger: 'bg-danger text-white',
}

export function Button({ variant = 'primary', size = 'md', className = '', type = 'button', ...props }: ButtonProps) {
  return (
    <button
      type={type}
      {...props}
      className={`lift inline-flex cursor-pointer items-center justify-center rounded-[10px] font-medium disabled:cursor-not-allowed disabled:opacity-50 ${BUTTON_SIZES[size]} ${BUTTON_STYLES[variant]} ${className}`}
    />
  )
}

type FieldProps = InputHTMLAttributes<HTMLInputElement> & {
  label: string
  hint?: ReactNode
  /** Extra classes for the <input> itself (className goes on the wrapping label). */
  inputClassName?: string
}

export function Field({ label, hint, className = '', inputClassName = '', ...props }: FieldProps) {
  return (
    <label className={`flex min-w-0 flex-col gap-1.5 text-[13px] text-muted ${className}`}>
      {label}
      <input
        {...props}
        className={`min-w-0 rounded-[10px] border border-edge bg-paper px-3 py-3 text-[15px] text-ink transition-colors outline-none focus:border-ink disabled:bg-sand/60 disabled:text-muted ${inputClassName}`}
      />
      {hint && <span className="text-xs text-faint">{hint}</span>}
    </label>
  )
}

const CONTROL = 'min-w-0 rounded-[10px] border border-edge bg-paper px-3 py-3 text-[15px] text-ink transition-colors outline-none focus:border-ink'

export function SelectField({
  label,
  className = '',
  children,
  ...props
}: SelectHTMLAttributes<HTMLSelectElement> & { label: string }) {
  return (
    <label className={`flex min-w-0 flex-col gap-1.5 text-[13px] text-muted ${className}`}>
      {label}
      <select {...props} className={CONTROL}>
        {children}
      </select>
    </label>
  )
}

export function TextareaField({
  label,
  className = '',
  ...props
}: TextareaHTMLAttributes<HTMLTextAreaElement> & { label: string }) {
  return (
    <label className={`flex min-w-0 flex-col gap-1.5 text-[13px] text-muted ${className}`}>
      {label}
      <textarea {...props} className={`${CONTROL} resize-y`} />
    </label>
  )
}

const ALERT_STYLES = {
  error: 'bg-danger-soft text-[#9a2f26]',
  success: 'bg-mint text-forest',
  info: 'bg-sand text-ink',
}

export function Alert({
  type = 'info',
  children,
}: {
  type?: 'error' | 'success' | 'info'
  children: ReactNode
}) {
  return (
    <div
      role={type === 'error' ? 'alert' : 'status'}
      className={`animate-fade-up rounded-[10px] px-3.5 py-2.5 text-[13px] ${ALERT_STYLES[type]}`}
    >
      {children}
    </div>
  )
}

export function Loading({ text = 'Carregando...' }: { text?: string }) {
  return <p className="py-12 text-center text-sm text-faint">{text}</p>
}

export function EmptyState({ children }: { children: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 rounded-2xl border border-dashed border-edge px-6 py-14 text-center text-muted">
      {children}
    </div>
  )
}

const BADGE_STYLES: Record<OrderStatus, string> = {
  AWAITING_PAYMENT: 'bg-sand text-[#7a5c1c]',
  PAID: 'bg-mint text-forest',
  PROCESSING: 'bg-terra-soft text-[#a4512d]',
  SHIPPED: 'bg-sand text-ink',
  DELIVERED: 'bg-forest text-cream',
  CANCELED: 'bg-danger-soft text-[#9a2f26]',
}

export function StatusBadge({ status }: { status: OrderStatus }) {
  return (
    <span className={`rounded-full px-3 py-1 text-xs font-semibold ${BADGE_STYLES[status]}`}>
      {STATUS_LABEL[status]}
    </span>
  )
}
