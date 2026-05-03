\NeedsTeXFormat{LaTeX2e}
\ProvidesClass{sliit-thesis}[2026/04/25 SLIIT FYP Thesis class]

\LoadClass[12pt,a4paper,oneside]{report}

\RequirePackage[T1]{fontenc}
\RequirePackage[utf8]{inputenc}
\RequirePackage{mathptmx}
\RequirePackage[english]{babel}
\RequirePackage[left=40mm,right=25mm,top=25mm,bottom=40mm]{geometry}
\RequirePackage{setspace}
\RequirePackage{graphicx}
\RequirePackage{booktabs}
\RequirePackage{tabularx}
\RequirePackage{array}
\RequirePackage{multirow}
\RequirePackage{longtable}
\RequirePackage{amsmath,amssymb}
\RequirePackage{enumitem}
\RequirePackage{caption}
\RequirePackage{subcaption}
\RequirePackage{fancyhdr}
\RequirePackage{titlesec}
\RequirePackage{tocloft}
\RequirePackage{xcolor}
\RequirePackage{tikz}
\usetikzlibrary{positioning, shapes.geometric, arrows.meta, calc, fit, backgrounds, patterns, decorations.pathreplacing}
\RequirePackage{pgfplots}
\pgfplotsset{compat=1.18}
\RequirePackage{listings}
\RequirePackage[hidelinks,breaklinks=true]{hyperref}
\RequirePackage[numbers,sort&compress]{natbib}

\onehalfspacing
\sloppy
\setlength{\emergencystretch}{2em}
\raggedbottom
\clubpenalty=10000
\widowpenalty=10000
\frenchspacing

\setcounter{secnumdepth}{3}
\setcounter{tocdepth}{3}

% Listings setup for code blocks
\definecolor{codebg}{RGB}{248,248,248}
\definecolor{codecomment}{RGB}{106,153,85}
\definecolor{codekw}{RGB}{0,0,180}
\definecolor{codestr}{RGB}{163,21,21}
\definecolor{codenum}{RGB}{0,128,0}

\lstset{
  backgroundcolor=\color{codebg},
  basicstyle=\ttfamily\footnotesize,
  commentstyle=\color{codecomment}\itshape,
  keywordstyle=\color{codekw}\bfseries,
  stringstyle=\color{codestr},
  numberstyle=\tiny\color{gray},
  numbers=left,
  numbersep=8pt,
  frame=single,
  framerule=0.4pt,
  rulecolor=\color{gray!40},
  breaklines=true,
  showstringspaces=false,
  tabsize=2,
  captionpos=b,
  xleftmargin=14pt,
  xrightmargin=4pt,
  belowskip=8pt,
  aboveskip=8pt,
}

\lstdefinelanguage{Rego}{
  keywords={package, import, default, allow, deny, true, false, with, as, in, if, else, not, some, every},
  comment=[l]{\#},
  string=[b]"
}

% Heading styles
\titleformat{\chapter}[block]
  {\normalfont\fontsize{14}{16}\bfseries\centering\MakeUppercase}
  {\chaptertitlename\ \thechapter:}{0.6em}{}
\titlespacing*{\chapter}{0pt}{10pt}{20pt}

\titleformat{\section}
  {\normalfont\fontsize{12}{14}\bfseries}{\thesection}{0.6em}{}
\titleformat{\subsection}
  {\normalfont\fontsize{12}{14}\bfseries}{\thesubsection}{0.6em}{}
\titleformat{\subsubsection}
  {\normalfont\fontsize{12}{14}\bfseries\itshape}{\thesubsubsection}{0.6em}{}

% TOC styling
\renewcommand{\cfttoctitlefont}{\hfill\normalfont\fontsize{14}{16}\bfseries\MakeUppercase}
\renewcommand{\cftaftertoctitle}{\hfill}
\renewcommand{\cftloftitlefont}{\hfill\normalfont\fontsize{14}{16}\bfseries\MakeUppercase}
\renewcommand{\cftafterloftitle}{\hfill}
\renewcommand{\cftlottitlefont}{\hfill\normalfont\fontsize{14}{16}\bfseries\MakeUppercase}
\renewcommand{\cftafterlottitle}{\hfill}

% Suppress thebibliography's auto \chapter*{Bibliography} so the
% manual \chapter*{Reference List} stays on the same page as the entries.
\makeatletter
\renewenvironment{thebibliography}[1]
  {\list{\@biblabel{\@arabic\c@enumiv}}%
        {\settowidth\labelwidth{\@biblabel{#1}}%
         \leftmargin\labelwidth
         \advance\leftmargin\labelsep
         \usecounter{enumiv}%
         \let\p@enumiv\@empty
         \renewcommand\theenumiv{\@arabic\c@enumiv}}%
   \sloppy
   \clubpenalty4000
   \@clubpenalty \clubpenalty
   \widowpenalty4000%
   \sfcode`\.\@m}
  {\def\@noitemerr
    {\@latex@warning{Empty `thebibliography' environment}}%
   \endlist}
\makeatother

% Pagination
\pagestyle{fancy}
\fancyhf{}
\renewcommand{\headrulewidth}{0pt}

\newcommand{\preliminarypages}{%
  \pagenumbering{roman}%
  \fancyfoot[C]{\thepage}%
  \fancyfoot[R]{}%
}

% Abstract heading: Title case, 12pt bold (per SLIIT guidelines section 1.4)
\newcommand{\abstractheading}{%
  \begingroup
  \centering
  {\fontsize{12}{16}\selectfont\bfseries Abstract\par}
  \vspace{6pt}
  \endgroup
}

% Body of abstract: 11pt single-spaced (per SLIIT guidelines section 1.4)
\newenvironment{abstractbody}{%
  \begin{singlespace}\fontsize{11}{14}\selectfont
}{%
  \end{singlespace}
}

\newcommand{\bodypages}{%
  \clearpage\pagenumbering{arabic}%
  \fancyfoot[C]{}%
  \fancyfoot[R]{\thepage}%
}

\newcommand{\thesistitle}{SanRats: A Deep-Customization Architecture for Multi-Tenant SaaS Platforms}
\newcommand{\thesissubtitle}{An End-to-End Framework Spanning Frontend, Middleware, Workflow, and Backend Layers}
\newcommand{\submissionmonth}{April 2026}
\newcommand{\degreename}{BSc (Hons) in Information Technology Specializing in Software Engineering}
\newcommand{\department}{Department of Computer Systems Engineering}
\newcommand{\institute}{Sri Lanka Institute of Information Technology}
\newcommand{\supervisorname}{Prof. Samantha Thelijjagoda}
\newcommand{\cosupervisorname}{Dr. Dharshana Kasthurirathna}

\newcommand{\studentname}{Group Submission}
\newcommand{\studentid}{Rivin Jayasuriya (IT22891518), Thusala Piyarisi (IT22326690),\\Avishka Wickramasooriya (IT22347244), Sachila Manamperi (IT22004772)}

\newcommand{\makecoverpage}{%
  \begin{titlepage}
    \thispagestyle{empty}
    \centering
    \vspace*{25mm}
    {\fontsize{16}{20}\bfseries\MakeUppercase{\thesistitle}\par}
    \vspace{6mm}
    {\fontsize{14}{18}\itshape \thesissubtitle\par}
    \vfill
    {\fontsize{14}{18}\selectfont \studentname\par}
    \vspace{4mm}
    {\fontsize{14}{18}\selectfont \studentid\par}
    \vspace{12mm}
    {\fontsize{12}{16}\selectfont Dissertation submitted in partial fulfillment of the requirements for the\par}
    {\fontsize{12}{16}\selectfont \degreename\par}
    \vfill
    {\fontsize{14}{18}\selectfont \department\par}
    \vspace{4mm}
    {\fontsize{14}{18}\selectfont \institute\par}
    {\fontsize{14}{18}\selectfont Sri Lanka\par}
    \vspace{12mm}
    {\fontsize{14}{18}\selectfont \submissionmonth\par}
    \vspace*{10mm}
  \end{titlepage}
}
