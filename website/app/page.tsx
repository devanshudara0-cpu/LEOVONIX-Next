import Link from 'next/link'

export const metadata = {
  title: 'LEOVONIX - Search & Stream Movies, Series & Anime',
  description: 'Real-time search across 12 premium sources. No fake movies, no pre-loaded catalog. Just search and stream.',
  openGraph: {
    title: 'LEOVONIX',
    description: 'Search & Stream Movies, Series & Anime',
    type: 'website',
  },
}

export default function Home() {
  return (
    <main className="min-h-screen bg-[#05060B] text-white font-sans">
      {/* Hero Section */}
      <section className="relative overflow-hidden">
        <div className="absolute inset-0 bg-gradient-to-b from-[#0B0E1A] via-[#05060B] to-[#05060B]" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,_var(--tw-gradient-stops))] from-[#00E5FF/10] via-transparent to-transparent" />
        
        <div className="relative max-w-6xl mx-auto px-4 py-20 md:py-32">
          <div className="text-center">
            <div className="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-[#00E5FF/15] border border-[#00E5FF/30] mb-6">
              <span className="w-2 h-2 rounded-full bg-[#00E5FF] animate-pulse" />
              <span className="text-[#00E5FF] text-sm font-medium">v2.0.1 - Real-Time Search & Zero Fake Movies</span>
            </div>
            
            <h1 className="text-5xl md:text-7xl font-black mb-6 tracking-tight">
              LEOVONIX
              <span className="block text-2xl md:text-3xl font-medium text-[#00E5FF] mt-2">Search & Stream</span>
            </h1>
            
            <p className="text-xl md:text-2xl text-gray-300 max-w-3xl mx-auto mb-10 leading-relaxed">
              Real-time search across <span className="text-[#00E5FF] font-bold">12 premium sources</span>. 
              No fake movies, no pre-loaded catalog. Just search and stream.
            </p>
            
            <div className="flex flex-col sm:flex-row gap-4 justify-center mb-16">
              <Link 
                href="https://github.com/devanshudara0-cpu/LEOVONIX-Next/releases/latest"
                className="group inline-flex items-center justify-center gap-2 px-8 py-4 rounded-xl bg-[#00E5FF] text-black font-bold text-lg hover:bg-[#00E5FF/90] transition-all shadow-[0_0_30px_rgba(0,229,255,0.3)]"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"/>
                </svg>
                Download Latest APK
              </Link>
              
              <Link 
                href="https://github.com/devanshudara0-cpu/LEOVONIX-Next"
                className="group inline-flex items-center justify-center gap-2 px-8 py-4 rounded-xl border border-white/20 text-white font-bold text-lg hover:bg-white/10 hover:border-[#00E5FF/50] transition-all"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 0C5.374 0 0 5.373 0 12c0 5.302 3.438 9.8 8.207 11.387.599.111.793-.261.793-.577v-2.234c-3.338.726-4.033-1.416-4.033-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.089-.745.083-.729.083-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.107-.775.418-1.305.762-1.604-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.535-1.524.117-3.176 0 0 1.008-.322 3.301 1.23A11.509 11.509 0 0112 5.803c1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.653 1.653.242 2.874.118 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.624-5.479 5.921.43.372.823 1.102.823 2.222v3.293c0 .319.192.694.801.576C20.566 21.797 24 17.3 24 12c0-6.627-5.373-12-12-12z"/>
                </svg>
                View on GitHub
              </Link>
            </div>
            
            <div className="flex flex-wrap justify-center gap-6 text-sm text-gray-400">
              <span className="flex items-center gap-1"><svg className="w-4 h-4 text-[#00E5FF]" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>12 Working Sources</span>
              <span className="flex items-center gap-1"><svg className="w-4 h-4 text-[#00E5FF]" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>~5s Search Speed</span>
              <span className="flex items-center gap-1"><svg className="w-4 h-4 text-[#00E5FF]" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>Zero Fake Movies</span>
              <span className="flex items-center gap-1"><svg className="w-4 h-4 text-[#00E5FF]" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>Offline Download</span>
            </div>
          </div>
        </div>
      </section>

      {/* Features Grid */}
      <section className="py-20 px-4 max-w-6xl mx-auto">
        <h2 className="text-3xl md:text-4xl font-bold text-center mb-16">
          <span className="text-[#00E5FF]">Features</span> Built for Streaming
        </h2>
        
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
          {features.map((feature, i) => (
            <div key={i} className="group p-6 rounded-2xl bg-[#0B0E1A] border border-white/10 hover:border-[#00E5FF/50] hover:bg-[#0B0E1A/80] transition-all">
              <div className="w-12 h-12 rounded-xl bg-[#00E5FF/15] flex items-center justify-center mb-4 group-hover:bg-[#00E5FF/30] transition-colors">
                <feature.icon className="w-6 h-6 text-[#00E5FF]" />
              </div>
              <h3 className="text-xl font-bold mb-2">{feature.title}</h3>
              <p className="text-gray-400">{feature.desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Sources */}
      <section className="py-20 px-4 max-w-6xl mx-auto bg-[#0B0E1A/50]">
        <h2 className="text-3xl md:text-4xl font-bold text-center mb-16">
          <span className="text-[#00E5FF]">12 Premium Sources</span>
        </h2>
        
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {sources.map((source, i) => (
            <div key={i} className="p-4 rounded-xl bg-[#05060B] border border-white/10 text-center">
              <div className="w-14 h-14 rounded-xl mx-auto mb-3 flex items-center justify-center" style={{backgroundColor: `${source.color}20`}}>
                <span className="text-2xl font-bold" style={{color: source.color}}>{source.short}</span>
              </div>
              <h4 className="font-bold mb-1">{source.name}</h4>
              <p className="text-sm text-gray-400">{source.desc}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Community */}
      <section className="py-20 px-4 max-w-6xl mx-auto text-center">
        <h2 className="text-3xl md:text-4xl font-bold mb-6">Join the Community</h2>
        <p className="text-gray-400 mb-8 max-w-2xl mx-auto">
          Get updates, request features, and connect with other users on our Telegram channel.
        </p>
        <Link 
          href="https://t.me/LEOVONIX"
          className="inline-flex items-center gap-3 px-8 py-4 rounded-xl bg-[#0088CC] text-white font-bold text-lg hover:bg-[#0088CC/90] transition-all"
        >
          <svg className="w-6 h-6" fill="currentColor" viewBox="0 0 24 24">
            <path d="M12 0C5.37 0 0 5.37 0 12s5.37 12 12 12 12-5.37 12-12S18.63 0 12 0zm5.21 17.34l-4.89-1.47c-.42-.12-.77-.13-1.13.04l-3.31 1.58-.96-3.17c-.11-.37-.05-.78.16-1.02l2.69-2.16-1.05-2.85c-.11-.3.21-.56.47-.5h2.84l1.07-2.59c.1-.25.4-.4.7-.3l2.02.71 1.94-1.73c.25-.22.58-.12.78.16l1.94 2.23 1.47-.78c.3-.16.62.04.7.38l1.12 2.53 2.86.47c.26.06.5.32.4.58l-1.08 2.94 2.72 2.18c.2.16.28.55.17.89z"/>
          </svg>
          Join @Dara_OG on Telegram
        </Link>
      </section>

      {/* Footer */}
      <footer className="py-12 px-4 border-t border-white/10">
        <div className="max-w-6xl mx-auto text-center text-gray-500 text-sm">
          <p>Made with <span className="text-[#E91E63]">♥</span> by Devanshu (@Dara_OG)</p>
          <p className="mt-2">LEOVONIX is not affiliated with any content providers. Stream responsibly.</p>
          <div className="mt-4 flex justify-center gap-6">
            <Link href="https://github.com/devanshudara0-cpu/LEOVONIX-Next" className="hover:text-[#00E5FF] transition-colors">GitHub</Link>
            <Link href="https://t.me/LEOVONIX" className="hover:text-[#0088CC] transition-colors">Telegram</Link>
            <Link href="https://github.com/devanshudara0-cpu/LEOVONIX-Next/releases" className="hover:text-gray-400 transition-colors">Releases</Link>
          </div>
        </div>
      </footer>
    </main>
  )
}

const features = [
  {
    title: 'Real-Time Search',
    desc: 'Search across all 12 sources simultaneously in ~5 seconds. No cached/fake results.',
    icon: SearchIcon
  },
  {
    title: '12 Working Sources',
    desc: 'HindMoviez, HDHub4u, VegaMovies, HiAnime, AnimePahe, Goojara, Cinemacity, TorraStream, YTS, StreamPlay, AllMovieLand, YouTube.',
    icon: ServerIcon
  },
  {
    title: 'Offline Downloads',
    desc: 'Download any movie or episode for offline viewing with resume support.',
    icon: DownloadIcon
  },
  {
    title: 'Smart Filters',
    desc: 'Filter by Movies, Web Series, Anime, 4K, Bollywood, Global - only relevant results.',
    icon: FilterIcon
  }
]

const sources = [
  { name: 'HindMoviez', short: 'HM', color: '#00E5FF', desc: 'Multi-lang Movies & Series' },
  { name: 'HDHub4u', short: 'H4', color: '#00E5FF', desc: '4K/HD Bollywood & Hollywood' },
  { name: 'VegaMovies', short: 'VM', color: '#00E5FF', desc: 'Fast 4K Dual Audio' },
  { name: 'HiAnime', short: 'HA', color: '#7C4DFF', desc: 'Anime Sub & Dub' },
  { name: 'AnimePahe', short: 'AP', color: '#7C4DFF', desc: 'High Quality Anime' },
  { name: 'Goojara', short: 'GJ', color: '#E91E63', desc: 'Movies, TV, Anime' },
  { name: 'Cinemacity', short: 'CC', color: '#E91E63', desc: 'Multi-language HD' },
  { name: 'TorraStream', short: 'TS', color: '#00C853', desc: 'Torrent 4K Streaming' },
  { name: 'YTS', short: 'YT', color: '#00C853', desc: 'YIFY Small Size Movies' },
  { name: 'StreamPlay', short: 'SP', color: '#38BDF8', desc: 'Multi-source Streaming' },
  { name: 'AllMovieLand', short: 'AL', color: '#38BDF8', desc: 'Hollywood, Bollywood, Dubbed' },
  { name: 'YouTube', short: 'YT', color: '#FF0000', desc: 'Official Trailers & Movies' }
]

function SearchIcon({className}) {
  return <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/></svg>
}
function ServerIcon({className}) {
  return <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M5 12h14M5 12a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v4a2 2 0 01-2 2M5 12a2 2 0 00-2 2v4a2 2 0 002 2h14a2 2 0 002-2v-4a2 2 0 00-2-2m-2-4h.01M17 16h.01"/></svg>
}
function DownloadIcon({className}) {
  return <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-8l-4-4m0 0L8 8m4-4v12"/></svg>
}
function FilterIcon({className}) {
  return <svg className={className} fill="none" stroke="currentColor" viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M3 4a1 1 0 011-1h16a1 1 0 011 1v2.586a1 1 0 01-.293.707l-6.414 6.414a1 1 0 00-.293.707V17l-4 4v-6.586a1 1 0 00-.293-.707L3.293 7.293A1 1 0 013 6.586V4z"/></svg>
}