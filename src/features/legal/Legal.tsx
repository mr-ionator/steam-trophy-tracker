import { useState } from 'react';
import { LEGAL_CONFIG, LEGAL_DOCS, LEGAL_VERSION } from './content';

/** Read-only viewer for the legal documents, with a tab per document. */
export function Legal() {
  const [active, setActive] = useState(LEGAL_DOCS[0].id);
  const doc = LEGAL_DOCS.find((d) => d.id === active) ?? LEGAL_DOCS[0];

  return (
    <div className="mx-auto max-w-3xl px-4 py-4">
      <div className="mb-4 flex flex-wrap gap-2">
        {LEGAL_DOCS.map((d) => (
          <button
            key={d.id}
            onClick={() => setActive(d.id)}
            className={`rounded-lg border px-3 py-1.5 text-sm transition-colors ${
              d.id === active
                ? 'border-steam-accent bg-steam-accent/15 text-slate-100'
                : 'border-white/10 bg-black/20 text-slate-300 hover:bg-white/5'
            }`}
          >
            {d.title}
          </button>
        ))}
      </div>

      <LegalBody docId={doc.id} />

      <p className="mt-6 border-t border-white/10 pt-3 text-xs text-slate-500">
        Version {LEGAL_VERSION} · {LEGAL_CONFIG.appName} is an unofficial fan project and is
        not affiliated with Valve Corporation.
      </p>
    </div>
  );
}

/** Renders one document's sections. Shared by the viewer and the acceptance gate. */
export function LegalBody({ docId }: { docId: string }) {
  const doc = LEGAL_DOCS.find((d) => d.id === docId);
  if (!doc) return null;
  return (
    <article>
      <h2 className="text-lg font-semibold text-slate-100">{doc.title}</h2>
      <p className="mb-4 text-sm text-slate-400">{doc.summary}</p>
      {doc.sections.map((s) => (
        <section key={s.heading} className="mb-4">
          <h3 className="mb-1 text-sm font-semibold text-slate-200">{s.heading}</h3>
          {s.body.map((p, i) => (
            <p key={i} className="mb-2 text-sm leading-relaxed text-slate-400">
              {p}
            </p>
          ))}
        </section>
      ))}
    </article>
  );
}
