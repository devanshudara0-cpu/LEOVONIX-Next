import Link from 'next/link'

export const metadata = {
  title: 'LEOVONIX v1.0 — Machined Streaming & Arcade Engine',
  description:
    'LEOVONIX v1.0 delivers precision search and streaming across verified movie, series, and anime extensions, built-in offline arcade games, Cloudflare DoH DNS, and a custom dark cyan hardware UI.',
  openGraph: {
    title: 'LEOVONIX v1.0',
    description: 'Precision Android Streaming, Verified Extensions & Offline Arcade',
    type: 'website',
  },
}

const APK_DOWNLOAD_URL =
  'https://github.com/devanshudara0-cpu/LEOVONIX-Next/releases/download/v1.0/leovonix-1.0.apk'

export default function Home() {
  return (
    <main className="min-h-screen bg-[#05060B] text-white font-sans">
      {/* Header Navbar */}
      <header className="sticky top-0 z-50 backdrop-blur-md bg-[#05060B]/85 border-b border-white/10">
        <div className="max-w-6xl mx-auto px-4 h-16 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <LeovonixLogo className="w-10 h-10" />
            <span className="font-black text-xl tracking-wider text-white">
              LEOVONIX <span className="text-xs font-semibold text-[#00E5FF] align-middle">v1.0</span>
            </span>
          </div>
          <a
            href={APK_DOWNLOAD_URL}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-[#00E5FF] text-[#05060B] font-bold text-sm hover:bg-[#33ECFF] transition-all"
          >
            <svg className="w-4 h-4" fill="currentColor" viewBox="0 0 24 24">
              <path d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z" />
            </svg>
            Download APK
          </a>
        </div>
      </header>

      {/* Hero Section */}
      <section className="relative overflow-hidden border-b border-white/10">
        <div className="absolute inset-0 bg-gradient-to-b from-[#0A101D] via-[#05060B] to-[#05060B]" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_rgba(0,229,255,0.14),_transparent_60%)]" />

        <div className="relative max-w-6xl mx-auto px-4 py-16 md:py-24">
          <div className="text-center">
            <div className="flex justify-center mb-6">
              <LeovonixLogo className="w-20 h-20 drop-shadow-[0_0_24px_rgba(0,229,255,0.35)]" />
            </div>
            <div className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-[#0D1526] border border-[#00E5FF]/35 mb-6">
              <span className="w-2 h-2 rounded-full bg-[#00E5FF] animate-pulse" />
              <span className="text-[#00E5FF] text-sm font-semibold tracking-wide">
                v1.0 Official Release — Machined Dark Cyan Edition
              </span>
            </div>

            <h1 className="text-5xl md:text-7xl font-black mb-6 tracking-tight">
              LEOVONIX
              <span className="block text-2xl md:text-3xl font-semibold text-[#00E5FF] mt-3">
                Search, Stream &amp; Play Without Clutter
              </span>
            </h1>

            <p className="text-lg md:text-xl text-gray-300 max-w-3xl mx-auto mb-10 leading-relaxed">
              Built from the ground up with a dark machined hardware interface, verified multi-server
              streaming extensions, built-in offline mini-games, and encrypted DNS bypass.
            </p>

            <div className="flex flex-col sm:flex-row gap-4 justify-center mb-14">
              <a
                href={APK_DOWNLOAD_URL}
                className="group inline-flex items-center justify-center gap-2 px-8 py-4 rounded-xl bg-[#00E5FF] text-[#05060B] font-bold text-lg hover:bg-[#33ECFF] transition-all shadow-[0_0_30px_rgba(0,229,255,0.35)]"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z" />
                </svg>
                Download LEOVONIX v1.0 APK
              </a>

              <Link
                href="https://github.com/devanshudara0-cpu/LEOVONIX-Next/releases"
                className="group inline-flex items-center justify-center gap-2 px-8 py-4 rounded-xl bg-[#0D1526] border border-[#2C3E5E] text-white font-bold text-lg hover:border-[#00E5FF]/60 transition-all"
              >
                <svg className="w-5 h-5 text-[#00E5FF]" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 0C5.374 0 0 5.373 0 12c0 5.302 3.438 9.8 8.207 11.387.599.111.793-.261.793-.577v-2.234c-3.338.726-4.033-1.416-4.033-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.089-.745.083-.729.083-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.107-.775.418-1.305.762-1.604-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.535-1.524.117-3.176 0 0 1.008-.322 3.301 1.23A11.509 11.509 0 0112 5.803c1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.653 1.653.242 2.874.118 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.624-5.479 5.921.43.372.823 1.102.823 2.222v3.293c0 .319.192.694.801.576C20.566 21.797 24 17.3 24 12c0-6.627-5.373-12-12-12z" />
                </svg>
                GitHub Releases
              </Link>
            </div>

            <div className="flex flex-wrap justify-center gap-6 text-sm text-gray-300">
              <span className="flex items-center gap-2">
                <span className="w-2 h-2 rounded-full bg-[#00E5FF]" />
                Verified Active Extensions
              </span>
              <span className="flex items-center gap-2">
                <span className="w-2 h-2 rounded-full bg-[#00E5FF]" />
                Machined Hardware UI &amp; Player Dock
              </span>
              <span className="flex items-center gap-2">
                <span className="w-2 h-2 rounded-full bg-[#00E5FF]" />
                Offline Arcade Games
              </span>
              <span className="flex items-center gap-2">
                <span className="w-2 h-2 rounded-full bg-[#00E5FF]" />
                Cloudflare DoH &amp; Offline Downloads
              </span>
            </div>
          </div>
        </div>
      </section>

      {/* Core Highlights */}
      <section className="py-20 px-4 max-w-6xl mx-auto">
        <h2 className="text-3xl md:text-4xl font-bold text-center mb-4">
          What&apos;s Inside <span className="text-[#00E5FF]">LEOVONIX v1.0</span>
        </h2>
        <p className="text-gray-400 text-center max-w-2xl mx-auto mb-14">
          Every module is tuned for fast search, reliable playback, and zero dead links.
        </p>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {features.map((feature, i) => (
            <div
              key={i}
              className="group p-6 rounded-2xl bg-[#0D1526] border border-[#283956] hover:border-[#00E5FF]/60 transition-all"
            >
              <div className="w-11 h-11 rounded-xl bg-[#00E5FF]/15 border border-[#00E5FF]/30 flex items-center justify-center mb-4">
                <feature.icon className="w-5 h-5 text-[#00E5FF]" />
              </div>
              <h3 className="text-xl font-bold mb-2 text-white">{feature.title}</h3>
              <p className="text-gray-400 text-sm leading-relaxed">{feature.desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Extension Repository */}
      <section className="py-16 px-4 max-w-6xl mx-auto">
        <div className="p-8 md:p-10 rounded-2xl bg-[#0A101D] border border-[#2C3E5E]">
          <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
            <div>
              <span className="text-xs font-bold uppercase tracking-widest text-[#00E5FF]">
                Auto-Pruned Official Repo
              </span>
              <h2 className="text-2xl md:text-3xl font-bold mt-2 mb-3">
                LEOVONIX Official Extensions
              </h2>
              <p className="text-gray-400 max-w-2xl text-sm md:text-base">
                Dead or broken providers are stripped automatically so your search results and
                extensions drawer stay fast and clean across Bollywood, Hollywood, Anime, Regional
                cinema, and Live Sports.
              </p>
            </div>
            <Link
              href="https://github.com/devanshudara0-cpu/leovonix-extensions"
              className="shrink-0 inline-flex items-center justify-center px-6 py-3 rounded-xl bg-[#141E33] border border-[#00E5FF]/40 text-[#00E5FF] font-semibold hover:bg-[#00E5FF] hover:text-[#05060B] transition-all"
            >
              View Extensions Repo
            </Link>
          </div>
        </div>
      </section>

      {/* Community & Support */}
      <section className="py-20 px-4 max-w-6xl mx-auto text-center">
        <h2 className="text-3xl md:text-4xl font-bold mb-4">Connect With LEOVONIX</h2>
        <p className="text-gray-400 mb-10 max-w-xl mx-auto">
          Get instant APK releases, server status updates, and direct developer support.
        </p>

        <div className="flex flex-wrap justify-center gap-4">
          <Link
            href="https://t.me/LEOVONIX"
            className="inline-flex items-center gap-2 px-7 py-3.5 rounded-xl bg-[#0088CC] text-white font-bold hover:opacity-90 transition-all"
          >
            Telegram Channel
          </Link>
          <Link
            href="https://www.instagram.com/leovonix_?bqrl=ZnRwZnAzb3gxaDJm"
            className="inline-flex items-center gap-2 px-7 py-3.5 rounded-xl bg-[#0D1526] border border-[#2C3E5E] text-white font-bold hover:border-[#00E5FF]/60 transition-all"
          >
            Instagram
          </Link>
          <a
            href="mailto:devanshudara0@gmail.com"
            className="inline-flex items-center gap-2 px-7 py-3.5 rounded-xl bg-[#0D1526] border border-[#2C3E5E] text-white font-bold hover:border-[#00E5FF]/60 transition-all"
          >
            Email Support
          </a>
        </div>
      </section>

      {/* Footer */}
      <footer className="py-10 px-4 border-t border-white/10">
        <div className="max-w-6xl mx-auto text-center text-gray-500 text-sm">
          <p className="text-gray-300 font-medium">LEOVONIX v1.0 — Built by Devanshu</p>
          <p className="mt-2">
            LEOVONIX indexes publicly available links via modular extensions and does not host any
            media files.
          </p>
          <div className="mt-4 flex flex-wrap justify-center gap-6">
            <Link href="/privacy" className="hover:text-[#00E5FF] transition-colors">
              Privacy Policy
            </Link>
            <Link href="/terms" className="hover:text-[#00E5FF] transition-colors">
              Terms &amp; Conditions
            </Link>
            <Link
              href="https://github.com/devanshudara0-cpu/LEOVONIX-Next"
              className="hover:text-[#00E5FF] transition-colors"
            >
              App Repo
            </Link>
            <Link
              href="https://github.com/devanshudara0-cpu/leovonix-extensions"
              className="hover:text-[#00E5FF] transition-colors"
            >
              Extensions Repo
            </Link>
            <Link href="https://t.me/LEOVONIX" className="hover:text-[#00E5FF] transition-colors">
              Telegram
            </Link>
          </div>
        </div>
      </footer>
    </main>
  )
}

const features = [
  {
    title: 'Machined Hardware UI',
    desc: 'Custom dark navy & electric cyan chassis, tactile LED navigation indicators, rocker switches, and telemetry seekbar player.',
    icon: SparkIcon,
  },
  {
    title: 'Verified Search & Auto-Prune',
    desc: 'Multi-provider search across active working extensions with automatic removal of stale or broken servers.',
    icon: SearchIcon,
  },
  {
    title: 'Precision Video Player',
    desc: 'Sub-millimeter scrub bar, machined glass control dock, gesture brightness/volume, speed selector, and subtitle styling.',
    icon: PlayIcon,
  },
  {
    title: 'Built-In Offline Arcade',
    desc: 'Play lightweight native offline games right inside the Games tab whenever you want a break between episodes.',
    icon: GameIcon,
  },
  {
    title: 'Cloudflare DoH & Fast Mirrors',
    desc: 'Built-in DNS-over-HTTPS helps bypass ISP blocks automatically with automatic domain failover.',
    icon: ShieldIcon,
  },
  {
    title: 'Offline Resume Downloads',
    desc: 'Save movies and full series episodes directly to internal or SD storage with background queue and PiP support.',
    icon: DownloadIcon,
  },
]

function SearchIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"
      />
    </svg>
  )
}

function SparkIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M4 6h16M4 12h16M4 18h10"
      />
    </svg>
  )
}

function PlayIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M14.752 11.168l-5.197-3.032A1 1 0 008 9.002v5.996a1 1 0 001.555.832l5.197-3.032a1 1 0 000-1.664z"
      />
      <rect x="3" y="4" width="18" height="16" rx="3" strokeWidth={2} />
    </svg>
  )
}

function GameIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M6 12h4m-2-2v4m7-3h.01M17 13h.01M7 7h10a4 4 0 014 4v3a3 3 0 01-5.12 2.12L14 14h-4l-1.88 2.12A3 3 0 013 14v-3a4 4 0 014-4z"
      />
    </svg>
  )
}

function ShieldIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M12 3l7 4v5c0 5-3.5 8.5-7 9-3.5-.5-7-4-7-9V7l7-4z"
      />
    </svg>
  )
}

function DownloadIcon({ className }: { className?: string }) {
  return (
    <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24">
      <path
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth={2}
        d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4"
      />
    </svg>
  )
}

function LeovonixLogo({ className }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 108 108" xmlns="http://www.w3.org/2000/svg">
      <circle cx="54" cy="54" r="46" fill="#05060B" stroke="#00E5FF" strokeOpacity="0.35" strokeWidth="2" />
      <circle cx="54" cy="54" r="40" fill="#0A1020" />
      <path d="M44,34 L44,74 L72,54 Z" fill="#00E5FF" />
      <path d="M40,40 L40,68 L28,40 Z" fill="#FF4D6D" fillOpacity="0.9" />
      <path d="M78,40 L78,68 L90,40 Z" fill="#7C4DFF" fillOpacity="0.9" />
    </svg>
  )
}