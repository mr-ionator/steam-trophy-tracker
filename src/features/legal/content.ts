/**
 * Legal documents shown in-app and gated behind first-run acceptance.
 *
 * ⚠️ THESE ARE TEMPLATES, NOT LEGAL ADVICE. They were not written by a lawyer.
 * Fill in LEGAL_CONFIG below and have a qualified lawyer review before you rely on
 * them. Bump LEGAL_VERSION whenever the text changes materially — users are re-prompted
 * to accept when it differs from what they previously agreed to.
 */

// ─── FILL THESE IN BEFORE DEPLOYING ──────────────────────────────────────────
export const LEGAL_CONFIG = {
  appName: 'Steam Trophy Tracker',
  operator: '[YOUR NAME OR ENTITY]',
  contactEmail: '[YOUR_CONTACT_EMAIL]',
  jurisdiction: '[YOUR COUNTRY / STATE]',
  siteUrl: '[YOUR_SITE_URL]',
};
// ─────────────────────────────────────────────────────────────────────────────

/** Bump when the documents materially change; forces re-acceptance. */
export const LEGAL_VERSION = '2026-09-07';

export interface LegalSection {
  heading: string;
  body: string[];
}

export interface LegalDoc {
  id: string;
  title: string;
  summary: string;
  sections: LegalSection[];
}

const C = LEGAL_CONFIG;

export const LEGAL_DOCS: LegalDoc[] = [
  {
    id: 'terms',
    title: 'Terms of Use',
    summary: 'The rules for using this service.',
    sections: [
      {
        heading: '1. Acceptance',
        body: [
          `By accessing or using ${C.appName} (the "Service"), you agree to these Terms of Use. If you do not agree, do not use the Service.`,
          `The Service is operated by ${C.operator} ("we", "us"). You must be old enough to form a binding contract in your jurisdiction to use the Service.`,
        ],
      },
      {
        heading: '2. What the Service does',
        body: [
          'The Service is a personal achievement tracker. It reads publicly available information from Steam profiles that you specify, and stores that information locally in your own browser or device.',
          'We do not host, sell, or distribute any game, game content, or user account. We do not provide accounts, logins, or cloud storage.',
        ],
      },
      {
        heading: '3. No affiliation with Valve',
        body: [
          'The Service is an independent, unofficial, fan-made tool. It is NOT affiliated with, endorsed by, sponsored by, or approved by Valve Corporation.',
          '"Steam", the Steam logo, and all related marks are trademarks and/or registered trademarks of Valve Corporation. All game names, artwork, achievement names, and icons are the property of their respective owners and are used for identification purposes only.',
        ],
      },
      {
        heading: '4. Your responsibilities',
        body: [
          'You agree to use the Service only for lawful, personal, non-commercial purposes.',
          'You agree not to: use the Service to access data you are not entitled to see; attempt to overload, disrupt, or circumvent rate limits or access controls; scrape, resell, or redistribute data obtained through the Service; or use the Service in any way that violates the Steam Subscriber Agreement or any applicable Valve terms.',
          'You are responsible for ensuring that your own use of the Service complies with the terms of any third-party service it interacts with.',
        ],
      },
      {
        heading: '5. Third-party services and availability',
        body: [
          'The Service depends on third-party systems operated by Valve that we do not control. Those systems may change, restrict access, or become unavailable at any time, which may break the Service partially or entirely, without notice.',
          'We may modify, suspend, or discontinue the Service at any time, for any reason, without liability to you.',
        ],
      },
      {
        heading: '6. Accuracy of data',
        body: [
          'Achievement data is provided on a best-effort basis and may be incomplete, delayed, or wrong. The Service also lets you manually mark achievements, which by design overrides fetched data. You should not treat anything shown by the Service as an authoritative record.',
        ],
      },
      {
        heading: '7. Disclaimer of warranties',
        body: [
          'THE SERVICE IS PROVIDED "AS IS" AND "AS AVAILABLE", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE, TITLE, ACCURACY, AND NON-INFRINGEMENT.',
          'WE DO NOT WARRANT THAT THE SERVICE WILL BE UNINTERRUPTED, SECURE, OR ERROR-FREE, OR THAT ANY DATA WILL BE ACCURATE OR PRESERVED.',
        ],
      },
      {
        heading: '8. Limitation of liability',
        body: [
          'TO THE MAXIMUM EXTENT PERMITTED BY LAW, IN NO EVENT SHALL THE OPERATOR BE LIABLE FOR ANY INDIRECT, INCIDENTAL, SPECIAL, CONSEQUENTIAL, EXEMPLARY, OR PUNITIVE DAMAGES, OR ANY LOSS OF DATA, PROFITS, OR GOODWILL, ARISING OUT OF OR RELATING TO YOUR USE OF THE SERVICE.',
          'TO THE MAXIMUM EXTENT PERMITTED BY LAW, OUR TOTAL AGGREGATE LIABILITY FOR ALL CLAIMS RELATING TO THE SERVICE SHALL NOT EXCEED THE GREATER OF (A) THE AMOUNT YOU PAID US FOR THE SERVICE IN THE PRECEDING TWELVE MONTHS, OR (B) USD $0, THE SERVICE BEING PROVIDED FREE OF CHARGE.',
          'Some jurisdictions do not allow certain limitations, so some of the above may not apply to you.',
        ],
      },
      {
        heading: '9. Indemnity',
        body: [
          'You agree to indemnify and hold harmless the operator from any claim, demand, loss, or expense (including reasonable legal fees) arising out of your use of the Service or your breach of these Terms.',
        ],
      },
      {
        heading: '10. Changes and governing law',
        body: [
          'We may update these Terms at any time. Continued use after changes take effect constitutes acceptance of the revised Terms.',
          `These Terms are governed by the laws of ${C.jurisdiction}, without regard to conflict-of-law rules.`,
          `Questions: ${C.contactEmail}`,
        ],
      },
    ],
  },
  {
    id: 'privacy',
    title: 'Privacy Policy',
    summary: 'What data exists, where it lives, and what we collect (almost nothing).',
    sections: [
      {
        heading: '1. Summary',
        body: [
          'This Service is local-first. Your tracked games, achievements, manual edits, and settings are stored on your own device, in your browser storage or app storage. We do not have a database of users and we cannot see your data.',
        ],
      },
      {
        heading: '2. What we store about you',
        body: [
          'Nothing on our servers. We operate no user accounts, no analytics, no advertising, no tracking cookies, and no third-party trackers.',
          'Data you enter (your Steam profile identifier, an optional Steam Web API key, and your preferences) is written only to your own device storage. Clearing your browser site data or uninstalling the app deletes it.',
        ],
      },
      {
        heading: '3. The proxy',
        body: [
          'Because web browsers cannot call Steam directly, requests from the website are forwarded through a stateless proxy we operate. The proxy passes each request straight to Steam and returns the response.',
          'The proxy is designed to store nothing and log no request contents. If you supply an optional Steam Web API key, that key passes through the proxy in transit as part of the request to Steam.',
          'Standard, transient infrastructure logs (such as IP address and timestamp) may be generated by our hosting provider for security and abuse prevention, and are subject to that provider’s retention practices.',
          'The Android app does not use the proxy at all; it contacts Steam directly from your device.',
        ],
      },
      {
        heading: '4. Third parties',
        body: [
          'Using the Service causes your device (or the proxy on your behalf) to contact Valve-operated services, and to load game and achievement images from Valve content delivery networks. Those requests are subject to Valve’s own privacy practices, which we do not control.',
          'If you use the "Find a guide" feature, you are sent to a third-party website of your choosing (Steam Community or a search engine), governed by that site’s policies.',
        ],
      },
      {
        heading: '5. Children',
        body: [
          'The Service is not directed to children under 13, and we do not knowingly collect personal information from them. Because we collect no personal information at all, we hold no such data to delete.',
        ],
      },
      {
        heading: '6. Your rights and contact',
        body: [
          'Because your data never leaves your device, you exercise access and deletion rights directly: view it in the app, and delete it by clearing site data or uninstalling.',
          `For privacy questions, contact ${C.contactEmail}.`,
        ],
      },
    ],
  },
  {
    id: 'disclaimer',
    title: 'Disclaimer & Attribution',
    summary: 'Independent fan project. Trademarks belong to their owners.',
    sections: [
      {
        heading: 'Unofficial and unaffiliated',
        body: [
          `${C.appName} is an independent, non-commercial fan project. It is not affiliated with, endorsed by, sponsored by, certified by, or in any way officially connected with Valve Corporation or any game publisher or developer.`,
        ],
      },
      {
        heading: 'Trademarks',
        body: [
          '"Steam" and the Steam logo are trademarks and/or registered trademarks of Valve Corporation in the U.S. and/or other countries. All other product names, logos, brands, game titles, achievement names, and images are the property of their respective owners.',
          'All company, product, and service names used here are for identification purposes only. Use of these names, trademarks, and brands does not imply endorsement.',
        ],
      },
      {
        heading: 'Content ownership',
        body: [
          'Game artwork, achievement icons, achievement names, and descriptions displayed by the Service are the property of their respective rights holders and are retrieved from publicly accessible Valve endpoints for the purpose of displaying your own achievement progress.',
        ],
      },
    ],
  },
  {
    id: 'dmca',
    title: 'Copyright / Takedown Policy',
    summary: 'How rights holders can request removal.',
    sections: [
      {
        heading: 'Our position',
        body: [
          'We respect the intellectual property rights of others. The Service does not host user-uploaded content. Game and achievement images are displayed from third-party (Valve) sources for identification of your own achievement progress.',
        ],
      },
      {
        heading: 'Submitting a notice',
        body: [
          `If you are a rights holder (or authorised agent) and believe content displayed by the Service infringes your copyright, send a written notice to ${C.contactEmail} including:`,
          '(a) a physical or electronic signature of the owner or authorised agent; (b) identification of the copyrighted work claimed to be infringed; (c) identification of the material claimed to be infringing and information reasonably sufficient to locate it; (d) your contact information; (e) a statement that you have a good-faith belief the use is not authorised by the owner, its agent, or the law; and (f) a statement, under penalty of perjury, that the information in the notice is accurate and that you are authorised to act on the owner’s behalf.',
        ],
      },
      {
        heading: 'Our response',
        body: [
          'We will review complete notices in good faith and expeditiously remove or disable access to material we control that is determined to be infringing. We will also honour valid requests from Valve Corporation regarding the display or retrieval of its data or marks.',
          'Counter-notices may be submitted to the same address and will be handled in accordance with applicable law.',
        ],
      },
    ],
  },
];
