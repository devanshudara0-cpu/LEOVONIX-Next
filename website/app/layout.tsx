import './globals.css'
import type { Metadata } from 'next'

export const metadata: Metadata = {
  title: 'LEOVONIX - Search & Stream Movies, Series & Anime',
  description: 'Real-time search across 12 premium sources. No fake movies, no pre-loaded catalog. Just search and stream.',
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