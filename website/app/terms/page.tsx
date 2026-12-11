import type { Metadata } from 'next'
import Link from 'next/link'

export const metadata: Metadata = {
  title: 'Terms & Conditions — LEOVONIX',
  description: 'Terms and Conditions for using the LEOVONIX Android application and website.',
}

export default function TermsPage() {
  return (
    <main className="min-h-screen bg-[#05060B] text-white selection:bg-[#00E5FF] selection:text-[#05060B]">
      <div className="max-w-3xl mx-auto px-4 py-14">
        <div className="mb-8 flex items-center justify-between gap-4">
          <Link
            href="/"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-[#0D1526] border border-[#2C3E5E] text-sm font-semibold text-gray-200 hover:border-[#00E5FF]/60 transition-all"
          >
            ← Back to Home
          </Link>
          <Link href="/privacy" className="text-xs font-bold uppercase tracking-widest text-[#00E5FF] hover:underline">
            Privacy Policy
          </Link>
        </div>

        <article className="p-6 md:p-10 rounded-2xl bg-[#0A101D] border border-[#2C3E5E] space-y-7">
          <header className="border-b border-white/10 pb-6">
            <h1 className="text-3xl md:text-4xl font-extrabold tracking-tight text-white">
              Terms &amp; Conditions
            </h1>
            <p className="mt-2 text-sm text-gray-400">
              Effective Date: December 11, 2026 • Application: LEOVONIX v1.0
            </p>
          </header>

          <p className="text-gray-300 leading-relaxed">
            By downloading or using <strong className="text-white">LEOVONIX</strong>, you agree to
            the following terms and conditions.
          </p>

          <section className="space-y-2">
            <h2 className="text-xl font-bold text-[#00E5FF]">
              1. Disclaimer of Warranties &amp; Software Usage
            </h2>
            <p className="text-gray-300 leading-relaxed">
              LEOVONIX operates strictly as a modular web utility framework and extension player.
              The software is provided &ldquo;as is&rdquo; without warranties of any kind, express
              or implied.
            </p>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">
              2. Third-Party Content &amp; External Resources
            </h2>
            <ul className="list-disc pl-5 space-y-2 text-gray-300">
              <li>
                <strong className="text-white">No Media Hosting:</strong> LEOVONIX does not host,
                upload, manage, or store digital media files on its own servers.
              </li>
              <li>
                <strong className="text-white">User Responsibility:</strong> Users are solely
                responsible for any external web modules or configurations they add into the app and
                must comply with applicable laws governing their region.
              </li>
            </ul>
          </section>

          <section className="space-y-2">
            <h2 className="text-xl font-bold text-[#00E5FF]">3. Limitation of Liability</h2>
            <p className="text-gray-300 leading-relaxed">
              In no event shall LEOVONIX or its developers be liable for any direct, indirect,
              incidental, or consequential damages resulting from the use or inability to use the
              application or external third-party links.
            </p>
          </section>

          <section className="space-y-2 border-t border-white/10 pt-6">
            <h2 className="text-xl font-bold text-[#00E5FF]">4. Contact Information</h2>
            <p className="text-gray-300 leading-relaxed">
              For questions or bug reports, contact{' '}
              <a
                href="mailto:devanshudara0@gmail.com"
                className="text-[#00E5FF] hover:underline"
              >
                devanshudara0@gmail.com
              </a>{' '}
              or join{' '}
              <a href="https://t.me/LEOVONIX" className="text-[#00E5FF] hover:underline">
                https://t.me/LEOVONIX
              </a>
              .
            </p>
          </section>
        </article>
      </div>
    </main>
  )
}
