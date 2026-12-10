"""Scope 3 Category 11 & Category 12 ESG CSV and PDF export service."""

from __future__ import annotations

import csv
import io
from reportlab.lib import colors
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import getSampleStyleSheet
from reportlab.platypus import Paragraph, SimpleDocTemplate, Spacer, Table, TableStyle


def build_esg_csv(brand_name: str, factor_version: str, rows: list[dict]) -> bytes:
    buf = io.StringIO()
    writer = csv.writer(buf)
    writer.writerow(["Brand", "Factor Version", "Scope 3 Category", "Verified Actions", "Avoided CO2e (kg)", "Methodology"])
    for r in rows:
        writer.writerow(
            [
                brand_name,
                factor_version,
                r["category"],
                r["verified_actions"],
                f"{r['avoided_co2e_kg']:.3f}",
                r["methodology"],
            ]
        )
    return buf.getvalue().encode("utf-8")


def build_esg_pdf(brand_name: str, period: str, factor_version: str, rows: list[dict]) -> bytes:
    buf = io.BytesIO()
    doc = SimpleDocTemplate(buf, pagesize=letter, title=f"GreenLoop ESG Report - {brand_name}")
    styles = getSampleStyleSheet()
    elements = [
        Paragraph(f"GreenLoop ESG Scope 3 Report — {brand_name}", styles["Title"]),
        Spacer(1, 8),
        Paragraph(
            f"Reporting period: {period} | Factor version: {factor_version} | Audit scope: Verified events only (Aggregated, zero consumer PII)",
            styles["Normal"],
        ),
        Spacer(1, 16),
    ]
    table_data = [["Scope 3 Category", "Verified Actions", "Avoided CO2e (kg)", "Methodology"]]
    for r in rows:
        table_data.append(
            [
                r["category"],
                str(r["verified_actions"]),
                f"{r['avoided_co2e_kg']:.3f}",
                r["methodology"],
            ]
        )
    table = Table(table_data, repeatRows=1)
    table.setStyle(
        TableStyle(
            [
                ("BACKGROUND", (0, 0), (-1, 0), colors.HexColor("#293711")),
                ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
                ("GRID", (0, 0), (-1, -1), 0.5, colors.HexColor("#C6C8BA")),
                ("BACKGROUND", (0, 1), (-1, -1), colors.HexColor("#FBF9F3")),
                ("FONTSIZE", (0, 0), (-1, -1), 9),
                ("PADDING", (0, 0), (-1, -1), 6),
            ]
        )
    )
    elements.append(table)
    doc.build(elements)
    return buf.getvalue()
