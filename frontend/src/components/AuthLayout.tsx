import type { ReactNode } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { Card, Container } from './ui'

export default function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  const { token } = useAuth()
  if (token) return <Navigate to="/" replace />

  return (
    <Container width={460} className="pt-14">
      <Card className="flex flex-col gap-5">
        <h1 className="font-serif text-[40px] leading-none font-normal">{title}</h1>
        {children}
      </Card>
    </Container>
  )
}
