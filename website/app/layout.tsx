import './globals.css'
import type { Metadata } from 'next'

export const metadata: Metadata = {
  title: 'LEOVONIX v1.0 — Machined Streaming & Arcade Engine',
  description:
    'LEOVONIX v1.0 delivers fast search & streaming across verified movie, series, and anime extensions, built-in offline arcade games, and Cloudflare DoH DNS.',
  icons: {
    icon: "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 108 108'%3E%3Ccircle cx='54' cy='54' r='46' fill='%2305060B'/%3E%3Ccircle cx='54' cy='54' r='40' fill='%230A1020'/%3E%3Cpath d='M44,34 L44,74 L72,54 Z' fill='%2300E5FF'/%3E%3Cpath d='M40,40 L40,68 L28,40 Z' fill='%23FF4D6D' fill-opacity='0.9'/%3E%3Cpath d='M78,40 L78,68 L90,40 Z' fill='%237C4DFF' fill-opacity='0.9'/%3E%3C/svg%3E",
  },
}

export default function RootLayout({
  children,
}: {
  children: React.ReactNode
}) {
  return (
    <html lang="en">
      <body className="antialiased">{children}</body>
    </html>
  )
}