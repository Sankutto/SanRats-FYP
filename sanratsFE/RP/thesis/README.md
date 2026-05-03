# SLIIT FYP Thesis — SanRats

Shared Overleaf LaTeX project for the SLIIT final-year project thesis deliverables: one group report and four individual summary reports, all compiling from a single source tree against a shared `sliit-thesis.cls`.

## Contents

| Report | Main file | Primary author |
|---|---|---|
| Group report | `group/main.tex` | All four |
| Individual — Frontend | `individual/rivin/main.tex` | Rivin Jayasuriya (IT22891518) |
| Individual — Middleware | `individual/thusala/main.tex` | Thusala Piyarisi (IT22326690) |
| Individual — Backend | `individual/avishka/main.tex` | Avishka Wickramasooriya (IT22347244) |
| Individual — Workflow | `individual/sachila/main.tex` | Sachila Manamperi (IT22004772) |

## Uploading to Overleaf

1. On Overleaf, create a new project → **Upload Project**.
2. Zip the entire `thesis/` directory and upload.
3. Compiler: **pdfLaTeX**. TeX Live: **2023** or later.

## Producing all 5 PDFs

Overleaf compiles one main file at a time, so you switch the main file 5 times to produce 5 PDFs. The fastest way:

1. **Menu (top-left) → Settings → Main document** dropdown
2. Select one of:
   - `group/main.tex`
   - `individual/rivin/main.tex`
   - `individual/thusala/main.tex`
   - `individual/avishka/main.tex`
   - `individual/sachila/main.tex`
3. Click **Recompile** (first compile takes ~60s; bib + cross-refs need 2–3 passes).
4. Click the **download PDF** icon at the top of the preview pane. Save it with a clear name (e.g. `SanRats-Group-Report.pdf`).
5. Repeat for each main file.

**If the bibliography page is empty:** click the small dropdown arrow next to the Recompile button → **Recompile from scratch**. This forces a fresh `bibtex` run. Required only on the first compile after upload, or when you change the `.bib` file.

**Alternative (5 separate projects):** if you find the main-file switching annoying, create 5 separate Overleaf projects, each containing the full `thesis/` tree, and set a different main file in each. Slightly duplicative but means each project produces its single PDF on every Recompile.

## Local compilation (if you have TeX Live installed)

From the `thesis/` directory:

```bash
# Group report
cd group && latexmk -pdf main.tex && cd ..
# Each individual
for who in rivin thusala avishka sachila; do
  cd individual/$who && latexmk -pdf main.tex && cd ../..
done
```

`latexmk` runs `pdflatex → bibtex → pdflatex → pdflatex` automatically and produces a clean PDF. Each PDF lands as `main.pdf` in its respective directory; rename them as needed.

## What's in this version

Every chapter contains substantive content (not stubs). Original TikZ/pgfplots figures are embedded directly in the LaTeX, so no external image files are required. Tables, code listings (Java, Go, Rego, SQL, JavaScript, JSON), and bar/line charts are inline.

### Group report — 8 chapters + appendices
- Ch.1 Introduction (paradox figure, sub-problem table)
- Ch.2 Literature Review (gap-summary table)
- Ch.3 Methodology (architecture figure, registry table, Rego listing, @ExtensionPoint listing)
- Ch.4 Testing & Implementation (23-service deployment table, OPA engine listing, aspect listing, four-level test table)
- Ch.5 Commercialization (pricing table, differentiation table)
- Ch.6 Results & Discussion (conditional-elimination table, scalability bar chart, latency bar chart, MTCP coefficient table, onboarding table)
- Ch.7 Student Contributions (responsibility map table)
- Ch.8 Conclusion (contributions summary table)
- Appendices A–F (architecture diagrams, API specs, code listings, deployment guide, test results, companion papers)

### Each individual report — 6 chapters with original figures
- Each runs ~22–28 pages including TOC and lists
- Per-student NEW TikZ figures (not reused from RPs):
  - **Rivin**: frontend topology, bootstrap sequence diagram, deploy-time bar chart, first-paint bar chart
  - **Thusala**: middleware request-flow, V(R) decision flow diamond chart, feasibility-region line chart, latency P50/95/99 chart, MTCP scatter plot
  - **Avishka**: backend service mesh, three-execution-modes diagram, four-fallback table, JSONB schema listing, aspect-overhead bar chart
  - **Sachila**: workflow architecture, BPMN flow, three-injection-points diagram, scalability bar chart, latency stack chart

## Formatting compliance

The custom class `sliit-thesis.cls` encodes every rule from the SLIIT Guidelines on Documentation and Submission of Dissertations:

- Times New Roman (`mathptmx`), 12 pt body
- Margins: 40 mm left + bottom, 25 mm top + right
- 1.5 line spacing for body text; single for abstract / tables / quotes
- Chapter headings: ALL CAPS, 14 pt bold, centred
- Section headings: Title case, 12 pt bold
- Sub-section headings: Sentence case, 12 pt bold
- Roman numerals centred at bottom for preliminary pages; Arabic numerals bottom-right from Chapter 1 onward

LaTeX packages used (auto-loaded by the class): `mathptmx`, `geometry`, `setspace`, `graphicx`, `booktabs`, `tabularx`, `multirow`, `longtable`, `amsmath`, `amssymb`, `enumitem`, `caption`, `subcaption`, `fancyhdr`, `titlesec`, `tocloft`, `xcolor`, `tikz` (with positioning, shapes.geometric, arrows.meta, calc, fit, backgrounds, patterns, decorations.pathreplacing libraries), `pgfplots` (compat 1.18), `listings`, `hyperref`, `natbib`.

## Global rules

- **No em dashes anywhere.** Standing project rule. Use commas for parenthetical clauses, en dashes (`--`) for ranges only.
- **Times New Roman everywhere.** Do not override the class's font setup.
- **Tenant order on title pages and contributions:** Rivin → Thusala → Avishka → Sachila.

## Student-macro swap (individual reports)

Each `individual/*/main.tex` overrides three macros at the top:

```latex
\renewcommand{\studentname}{...}
\renewcommand{\studentid}{...}
\renewcommand{\thesistitle}{...}
```

No other file needs changing per student; the cover page, declaration, and running headers all pick up these macros automatically.

## Known follow-ups (optional, not blocking submission)

- **Declaration signatures.** Print, sign, scan, then either insert the scan into `common/declaration.tex` via `\includegraphics`, or sign the printed PDF.
- **Companion papers as PDF.** Appendix F currently lists the three RP papers. To physically include the PDFs in the appendix, use the `pdfpages` package and `\includepdf[pages=-]{path/to/RP1.pdf}`.
- **OpenAPI YAMLs.** Appendix B lists the API surfaces. To include the full YAMLs, drop them under `common/api/` and reference with `\lstinputlisting[language=yaml]{...}`.
