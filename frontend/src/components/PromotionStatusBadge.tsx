import type { PromotionStatus } from '../api/types'
import { PROMOTION_STATUS_LABEL } from '../lib/format'

const STYLES: Record<PromotionStatus, string> = {
  ACTIVE: 'bg-mint text-forest',
  INACTIVE: 'bg-sand text-muted',
  SCHEDULED: 'bg-sand text-ink',
  ENDED: 'bg-danger-soft text-[#9a2f26]',
}

export default function PromotionStatusBadge({ status }: { status: PromotionStatus }) {
  return (
    <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${STYLES[status]}`}>
      {PROMOTION_STATUS_LABEL[status]}
    </span>
  )
}
