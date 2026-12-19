import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import QRCode from 'qrcode';
import { Check, Copy, Download, ExternalLink, MessageCircle, X } from 'lucide-react';
import type { PassResponse } from '../types/api';
import { buildWhatsAppShareUrl, formatTime } from '../lib/format';

interface PassModalProps {
  data: PassResponse;
  onClose: () => void;
}

export function PassModal({ data, onClose }: PassModalProps) {
  const [qrDataUrl, setQrDataUrl] = useState<string>('');
  const [copied, setCopied] = useState(false);

  const publicVerifyUrl =
    typeof window !== 'undefined' && window.location.origin
      ? `${window.location.origin}/verify/${data.pass.passId}`
      : data.verificationUrl;

  useEffect(() => {
    let active = true;
    QRCode.toDataURL(publicVerifyUrl, { width: 220, margin: 1 })
      .then((url) => {
        if (active) setQrDataUrl(url);
      })
      .catch(() => {
        if (active) setQrDataUrl('');
      });
    return () => {
      active = false;
    };
  }, [publicVerifyUrl]);

  useEffect(() => {
    function handleKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape') {
        onClose();
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onClose]);

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(publicVerifyUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // Clipboard API unavailable in restricted contexts.
    }
  }

  const { pass, disclaimer } = data;
  const whatsappUrl = buildWhatsAppShareUrl(
    publicVerifyUrl,
    pass.origin,
    pass.transferStation,
    pass.destination
  );

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center overscroll-contain bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="late-pass-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="max-h-[92vh] w-full max-w-2xl overflow-y-auto overscroll-contain rounded-xl border border-slate-200 bg-white shadow-xl">
        <div className="flex items-start justify-between border-b border-slate-200 bg-slate-900 px-6 py-4 text-white">
          <div>
            <h2 id="late-pass-modal-title" className="text-lg font-semibold">
              Digital Late Pass Report
            </h2>
            <p className="mt-0.5 font-mono text-xs text-slate-300">
              {pass.passId}
              {pass.simulation ? ' • Simulation scenario' : ''}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Late Pass modal"
            className="rounded-md p-1.5 text-slate-300 hover:bg-slate-800 hover:text-white focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <div className="grid gap-6 p-6 sm:grid-cols-[1fr_205px]">
          <dl className="space-y-2.5 text-sm">
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">Route</dt>
              <dd className="text-right font-medium text-slate-900">
                {pass.origin} → {pass.transferStation} → {pass.destination}
              </dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">First service</dt>
              <dd className="font-mono font-medium text-slate-900">{pass.serviceNumber}</dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">Reported delay</dt>
              <dd className="font-mono font-semibold tabular-nums text-rose-700">
                {pass.reportedDelayMinutes} min
              </dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">Reason</dt>
              <dd className="text-right font-medium text-slate-900">{pass.reportedReason}</dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">Source</dt>
              <dd className="text-right text-slate-800">
                {pass.source} ({pass.sourceType})
              </dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-100 pb-2">
              <dt className="text-slate-500">Source updated</dt>
              <dd className="font-mono text-xs tabular-nums text-slate-700">{formatTime(pass.sourceUpdatedAt)}</dd>
            </div>
            <div className="flex justify-between gap-4">
              <dt className="text-slate-500">Generated</dt>
              <dd className="font-mono text-xs tabular-nums text-slate-700">{formatTime(pass.generatedAt)}</dd>
            </div>
          </dl>

          <div className="flex flex-col items-center justify-center rounded-lg border border-slate-200 bg-slate-50 p-4 text-center">
            {qrDataUrl ? (
              <img
                src={qrDataUrl}
                width={160}
                height={160}
                alt={`QR code verifying ${pass.passId}`}
                className="h-40 w-40 rounded bg-white p-1"
              />
            ) : (
              <div className="flex h-40 w-40 items-center justify-center text-xs text-slate-500">
                Rendering QR…
              </div>
            )}
            <Link
              to={`/verify/${pass.passId}`}
              className="mt-2.5 inline-flex items-center gap-1 rounded text-xs font-medium text-slate-700 underline underline-offset-2 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
            >
              Open verification page
              <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
            <button
              type="button"
              onClick={copyLink}
              className="mt-2 inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-teal-700" aria-hidden="true" /> : <Copy className="h-3.5 w-3.5" aria-hidden="true" />}
              {copied ? 'Copied link' : 'Copy link'}
            </button>
          </div>
        </div>

        <div className="mx-6 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-xs leading-relaxed text-amber-950">
          {disclaimer}
        </div>

        <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-6 py-4">
          <button
            type="button"
            onClick={async () => {
              const { downloadLatePassPdf } = await import('../lib/pdf');
              downloadLatePassPdf(data, qrDataUrl, publicVerifyUrl);
            }}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
          >
            <Download className="h-4 w-4" aria-hidden="true" />
            Download PDF
          </button>

          <a
            href={whatsappUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-2 rounded-lg border border-emerald-700 bg-emerald-700 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-emerald-800"
          >
            <MessageCircle className="h-4 w-4" aria-hidden="true" />
            Open WhatsApp update
          </a>
        </div>
      </div>
    </div>
  );
}
