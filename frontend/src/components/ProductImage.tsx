import { useState } from 'react'

const TONES = [
  { bg: '#ebe4d9', fg: '#c9bda9' },
  { bg: '#e3ece6', fg: '#b5c9bd' },
  { bg: '#f3e1d6', fg: '#e0bba5' },
  { bg: '#e9e1d4', fg: '#cdbf9f' },
  { bg: '#dfe6e0', fg: '#aebfb3' },
]

export default function ProductImage({
  seed,
  label,
  src,
  alt,
  className = '',
}: {
  seed: number
  label: string
  src?: string | null
  /** Alt text of the photo; falls back to the label. */
  alt?: string | null
  className?: string
}) {
  // If the photo fails to load (deleted, server down) we show the placeholder instead of a broken icon.
  const [failedSrc, setFailedSrc] = useState<string | null>(null)

  if (src && src !== failedSrc) {
    return (
      <img
        src={src}
        alt={alt || label}
        loading="lazy"
        onError={() => setFailedSrc(src)}
        className={`h-full w-full object-cover transition-transform duration-[900ms] ease-[cubic-bezier(.2,.7,.2,1)] group-hover:scale-105 ${className}`}
      />
    )
  }

  const tone = TONES[seed % TONES.length]

  return (
    <div
      role="img"
      aria-label={label}
      className={`relative grid h-full w-full place-items-center overflow-hidden transition-transform duration-[900ms] ease-[cubic-bezier(.2,.7,.2,1)] group-hover:scale-105 ${className}`}
      style={{ background: tone.bg }}
    >
      <span className="font-serif text-[min(34vw,140px)] leading-none italic select-none" style={{ color: tone.fg }}>
        {label.trim().charAt(0).toUpperCase()}
      </span>
    </div>
  )
}
