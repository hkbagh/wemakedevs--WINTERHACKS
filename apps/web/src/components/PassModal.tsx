import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import QRCode from 'qrcode';
import { AlertCircle, Check, Copy, Download, ExternalLink, MessageCircle } from 'lucide-react';
import type { PassResponse } from '../types/api';
import { buildWhatsAppShareUrl, formatTime } from '../lib/format';
import { Alert, AlertDescription } from './ui/alert';
import { Badge } from './ui/badge';
import { Button } from './ui/button';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from './ui/dialog';
import { Separator } from './ui/separator';

interface PassModalProps {
  data: PassResponse;
  onClose: () => void;
}

export function PassModal({ data, onClose }: PassModalProps) {
  const [qrDataUrl, setQrDataUrl] = useState<string>('');
  const [copied, setCopied] = useState(false);
  const [downloadingPdf, setDownloadingPdf] = useState(false);
  const [pdfError, setPdfError] = useState<string | null>(null);
  const copyTimerRef = useRef<number | null>(null);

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
    return () => {
      if (copyTimerRef.current !== null) {
        window.clearTimeout(copyTimerRef.current);
      }
    };
  }, []);

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(publicVerifyUrl);
      setCopied(true);
      if (copyTimerRef.current !== null) {
        window.clearTimeout(copyTimerRef.current);
      }
      copyTimerRef.current = window.setTimeout(() => setCopied(false), 2000);
    } catch {
      // Clipboard API unavailable in restricted contexts.
    }
  }

  async function handleDownloadPdf() {
    setDownloadingPdf(true);
    setPdfError(null);
    try {
      const { downloadLatePassPdf } = await import('../lib/pdf');
      downloadLatePassPdf(data, qrDataUrl, publicVerifyUrl);
    } catch {
      setPdfError('Unable to generate PDF in this browser.');
    } finally {
      setDownloadingPdf(false);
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
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="p-0">
        <DialogHeader>
          <div className="flex flex-wrap items-center gap-2">
            <DialogTitle>Late Pass Report</DialogTitle>
            {pass.simulation ? (
              <Badge variant="fog" className="border-indigo-400/50 bg-indigo-950/60 text-indigo-100">
                Simulation
              </Badge>
            ) : null}
          </div>
          <DialogDescription>{pass.passId}</DialogDescription>
        </DialogHeader>

        <div className="grid gap-6 p-6 sm:grid-cols-[1fr_210px]">
          <dl className="space-y-2.5 text-sm">
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Route</dt>
              <dd className="text-right font-medium text-foreground">
                {pass.origin} → {pass.transferStation} → {pass.destination}
              </dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">First service</dt>
              <dd className="font-mono font-medium text-foreground">{pass.serviceNumber}</dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Reported delay</dt>
              <dd className="font-mono font-semibold tabular-nums text-rose-700">
                {pass.reportedDelayMinutes} min
              </dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Reason</dt>
              <dd className="text-right font-medium text-foreground">{pass.reportedReason}</dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Source</dt>
              <dd className="text-right text-foreground">
                {pass.source} ({pass.sourceType})
              </dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Source updated</dt>
              <dd className="font-mono text-xs tabular-nums text-muted-foreground">
                {formatTime(pass.sourceUpdatedAt)}
              </dd>
            </div>
            <Separator />
            <div className="flex justify-between gap-4">
              <dt className="text-muted-foreground">Generated</dt>
              <dd className="font-mono text-xs tabular-nums text-muted-foreground">{formatTime(pass.generatedAt)}</dd>
            </div>
          </dl>

          <div className="flex flex-col items-center justify-center rounded-xl border border-border bg-secondary/60 p-4 text-center">
            {qrDataUrl ? (
              <img
                src={qrDataUrl}
                width={160}
                height={160}
                alt={`QR code verifying ${pass.passId}`}
                className="h-40 w-40 rounded-lg border border-border bg-white p-1.5 shadow-2xs"
              />
            ) : (
              <div className="flex h-40 w-40 items-center justify-center text-xs text-muted-foreground">
                Rendering QR…
              </div>
            )}
            <Link
              to={`/verify/${pass.passId}`}
              className="mt-3 inline-flex items-center gap-1 rounded text-xs font-medium text-foreground underline underline-offset-2 hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
            >
              Open verify page
              <ExternalLink className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
            <Button type="button" variant="outline" size="sm" onClick={() => void copyLink()} className="mt-2 w-full">
              {copied ? <Check className="h-3.5 w-3.5 text-teal-700" aria-hidden="true" /> : <Copy className="h-3.5 w-3.5" aria-hidden="true" />}
              {copied ? 'Link copied' : 'Copy verify link'}
            </Button>
          </div>
        </div>

        <div className="space-y-3 px-6 pb-5">
          {pdfError ? (
            <Alert variant="destructive">
              <AlertCircle className="h-4 w-4" aria-hidden="true" />
              <AlertDescription>{pdfError}</AlertDescription>
            </Alert>
          ) : null}
          <Alert variant="warning">
            <AlertCircle className="h-4 w-4" aria-hidden="true" />
            <AlertDescription>{disclaimer}</AlertDescription>
          </Alert>
        </div>

        <DialogFooter>
          <Button type="button" disabled={downloadingPdf || !qrDataUrl} onClick={() => void handleDownloadPdf()}>
            <Download className="h-4 w-4" aria-hidden="true" />
            {downloadingPdf ? 'Generating PDF…' : 'Download PDF'}
          </Button>

          <Button asChild variant="whatsapp">
            <a href={whatsappUrl} target="_blank" rel="noopener noreferrer">
              <MessageCircle className="h-4 w-4" aria-hidden="true" />
              Share on WhatsApp
            </a>
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
