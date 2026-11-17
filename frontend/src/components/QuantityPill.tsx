export default function QuantityPill({
  value,
  onChange,
  disabled,
  max,
  size = 'md',
}: {
  value: number
  onChange: (next: number) => void
  disabled?: boolean
  max?: number
  size?: 'sm' | 'md'
}) {
  const box = size === 'sm' ? 'h-8 w-8 text-base' : 'h-9 w-9 text-lg'

  return (
    <div className="flex items-center rounded-full border border-edge">
      <button
        type="button"
        aria-label="Diminuir quantidade"
        disabled={disabled}
        onClick={() => onChange(value - 1)}
        className={`${box} cursor-pointer rounded-full transition-colors hover:bg-sand-2 disabled:opacity-50`}
      >
        −
      </button>
      <span className="min-w-5 text-center text-sm font-medium">{value}</span>
      <button
        type="button"
        aria-label="Aumentar quantidade"
        disabled={disabled || (max !== undefined && value >= max)}
        onClick={() => onChange(value + 1)}
        className={`${box} cursor-pointer rounded-full transition-colors hover:bg-sand-2 disabled:opacity-40`}
      >
        +
      </button>
    </div>
  )
}
