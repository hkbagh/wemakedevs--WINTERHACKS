import { jsPDF } from 'jspdf';
import type { PassResponse } from '../types/api';
import { formatTime } from './format';

export function downloadLatePassPdf(data: PassResponse, qrDataUrl: string, publicVerifyUrl: string): void {
  const { pass, disclaimer } = data;
  const doc = new jsPDF({ unit: 'pt', format: 'a4' });

  doc.setFillColor(15, 23, 42);
  doc.rect(0, 0, 595, 86, 'F');

  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(18);
  doc.text('LATE PASS — CONNECTION DISRUPTION REPORT', 40, 42);

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(10);
  doc.text(`Pass ID: ${pass.passId}${pass.simulation ? '   [SIMULATION DATA]' : ''}`, 40, 64);

  doc.setTextColor(15, 23, 42);
  let y = 122;
  const rows: Array<[string, string]> = [
    ['Route', `${pass.origin} -> ${pass.transferStation} -> ${pass.destination}`],
    ['First Service', pass.serviceNumber],
    ['Disruption Station', pass.station],
    ['Reported Delay', `${pass.reportedDelayMinutes} minutes`],
    ['Reported Reason', pass.reportedReason],
    ['Risk Status', pass.riskStatus],
    ['Data Source', `${pass.source} (${pass.sourceType})`],
    ['Source Updated At', formatTime(pass.sourceUpdatedAt)],
    ['Pass Generated At', formatTime(pass.generatedAt)],
    ['Simulation Mode', pass.simulation ? 'YES — Demonstration Scenario' : 'No'],
  ];

  rows.forEach(([label, val]) => {
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10);
    doc.text(label, 40, y);
    doc.setFont('helvetica', 'normal');
    doc.text(val, 185, y, { maxWidth: 230 });
    y += 24;
  });

  if (qrDataUrl) {
    doc.addImage(qrDataUrl, 'PNG', 430, 114, 125, 125);
    doc.setFontSize(8.5);
    doc.text('Scan to verify record', 446, 254);
  }

  doc.setDrawColor(203, 213, 225);
  doc.line(40, y + 14, 555, y + 14);

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9.5);
  doc.text('Public Verification URL', 40, y + 36);
  doc.setFont('helvetica', 'normal');
  doc.text(publicVerifyUrl, 40, y + 52, { maxWidth: 515 });

  doc.setFillColor(248, 250, 252);
  doc.rect(40, y + 74, 515, 76, 'F');
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9);
  doc.text('Scope & Attribution Notice', 52, y + 94);
  doc.setFont('helvetica', 'normal');
  doc.text(disclaimer, 52, y + 112, { maxWidth: 490 });

  doc.save(`${pass.passId}.pdf`);
}
