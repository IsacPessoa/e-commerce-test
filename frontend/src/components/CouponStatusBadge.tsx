import type { CouponStatus } from '../api/types'
import { COUPON_STATUS_LABEL } from '../lib/format'

const STYLES: Record<CouponStatus, string> = {
  ACTIVE: 'bg-mint text-forest',
  INACTIVE: 'bg-sand text-muted',
  SCHEDULED: 'bg-sand text-ink',
  EXPIRED: 'bg-danger-soft text-[#9a2f26]',
  EXHAUSTED: 'bg-terra-soft text-[#a4512d]',
}

export default function CouponStatusBadge({ status }: { status: CouponStatus }) {
  return (
    <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${STYLES[status]}`}>
      {COUPON_STATUS_LABEL[status]}
    </span>
  )
}
