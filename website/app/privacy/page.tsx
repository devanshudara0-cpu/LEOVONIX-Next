import type { Metadata } from 'next'
import Link from 'next/link'

export const metadata: Metadata = {
  title: 'Privacy Policy — LEOVONIX',
  description:
    'Official Privacy Policy for the LEOVONIX Android application and LEOVONIX Instant Arcade.',
}

export default function PrivacyPolicyPage() {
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
          <span className="text-xs font-bold uppercase tracking-widest text-[#00E5FF]">
            LEOVONIX Legal
          </span>
        </div>

        <article className="p-6 md:p-10 rounded-2xl bg-[#0A101D] border border-[#2C3E5E] space-y-7">
          <header className="border-b border-white/10 pb-6">
            <h1 className="text-3xl md:text-4xl font-extrabold tracking-tight text-white">
              Privacy Policy
            </h1>
            <p className="mt-2 text-sm text-gray-400">
              Effective Date: December 11, 2026 • Application: LEOVONIX v1.0
            </p>
          </header>

          <p className="text-gray-300 leading-relaxed">
            At <strong className="text-white">LEOVONIX</strong>, protecting the privacy of our users
            is a core priority. This Privacy Policy explains what information the LEOVONIX Android
            application and website handle, how data stays on your device, and your rights when
            using third-party modules or external web services.
          </p>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">1. Information We Collect</h2>
            <p className="text-gray-300 leading-relaxed">
              LEOVONIX is built with a strict Privacy-First architecture:
            </p>
            <ul className="list-disc pl-5 space-y-2 text-gray-300">
              <li>
                <strong className="text-white">No Account or Registration Required:</strong> You do
                not need to create an account, sign in, or submit a name, phone number, email
                address, or physical address to use LEOVONIX.
              </li>
              <li>
                <strong className="text-white">No Tracking Analytics or Ad Profiling:</strong>{' '}
                LEOVONIX does not run behavioral tracking SDKs or sell personal user profiles to
                data brokers.
              </li>
              <li>
                <strong className="text-white">Local Device Storage Only:</strong> Your app
                preferences, bookmarks, playback history, high scores for LEOVONIX Instant Arcade
                offline games, and installed extension configurations remain stored locally on your
                Android device.
              </li>
            </ul>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">
              2. Offline Arcade &amp; Network Usage
            </h2>
            <ul className="list-disc pl-5 space-y-2 text-gray-300">
              <li>
                <strong className="text-white">LEOVONIX Instant Arcade:</strong> Built-in games run
                locally on-device without external ad networks or telemetry uploads. Best scores are
                stored solely in local WebView storage.
              </li>
              <li>
                <strong className="text-white">DNS-over-HTTPS (DoH) &amp; Updates:</strong> When
                you check for repository updates or load media links, standard network requests (such
                as resolving domains via Cloudflare DoH or fetching repository manifests) are sent
                directly from your device.
              </li>
            </ul>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">3. Diagnostics &amp; Crash Logs</h2>
            <p className="text-gray-300 leading-relaxed">
              Diagnostic crash logs are stored locally on your device and are never transmitted
              automatically. They are only shared if you manually export or send a bug report to
              support.
            </p>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">
              4. Third-Party Modules &amp; External Websites
            </h2>
            <p className="text-gray-300 leading-relaxed">
              LEOVONIX operates as a modular player framework. When you install or enable external
              extension modules or open external URLs, you interact directly with those third-party
              services. LEOVONIX does not host external media files and has no control over the
              privacy practices or content policies of third-party websites or repositories.
            </p>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">5. Children&apos;s Privacy</h2>
            <p className="text-gray-300 leading-relaxed">
              LEOVONIX does not knowingly collect any personally identifiable information from
              children under the age of 13.
            </p>
          </section>

          <section className="space-y-3">
            <h2 className="text-xl font-bold text-[#00E5FF]">6. Changes to This Policy</h2>
            <p className="text-gray-300 leading-relaxed">
              We may update this Privacy Policy from time to time to reflect app improvements or
              legal requirements. Updates will be posted on this page with a revised effective date.
            </p>
          </section>

          <section className="space-y-3 border-t border-white/10 pt-6">
            <h2 className="text-xl font-bold text-[#00E5FF]">7. Contact Us</h2>
            <p className="text-gray-300 leading-relaxed">
              If you have questions about this Privacy Policy or need assistance:
            </p>
            <ul className="space-y-2 text-gray-300 text-sm">
              <li>
                <strong className="text-white">Email:</strong>{' '}
                <a
                  href="mailto:devanshudara0@gmail.com"
                  className="text-[#00E5FF] hover:underline"
                >
                  devanshudara0@gmail.com
                </a>
              </li>
              <li>
                <strong className="text-white">Telegram:</strong>{' '}
                <a
                  href="https://t.me/LEOVONIX"
                  className="text-[#00E5FF] hover:underline"
                >
                  https://t.me/LEOVONIX
                </a>
              </li>
              <li>
                <strong className="text-white">Instagram:</strong>{' '}
                <a
                  href="https://www.instagram.com/leovonix_?bqrl=ZnRwZnAzb3gxaDJm"
                  className="text-[#00E5FF] hover:underline"
                >
                  @leovonix_
                </a>
              </li>
              <li>
                <strong className="text-white">GitHub:</strong>{' '}
                <a
                  href="https://github.com/devanshudara0-cpu/LEOVONIX-Next"
                  className="text-[#00E5FF] hover:underline"
                >
                  github.com/devanshudara0-cpu/LEOVONIX-Next
                </a>
              </li>
            </ul>
          </section>
        </article>
      </div>
    </main>
  )
}
