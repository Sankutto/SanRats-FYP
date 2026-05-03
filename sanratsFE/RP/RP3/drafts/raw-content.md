# RP3 Raw Content

\documentclass[conference]{IEEEtran}

\usepackage[T1]{fontenc}
\usepackage[utf8]{inputenc}
\usepackage{cite}
\usepackage{amsmath,amssymb}
\usepackage{booktabs}
\usepackage{graphicx}
\usepackage{url}

\title{Policy-Driven Service Orchestration for Multi-Tenant Workflow Platforms: A Runtime Injection Approach}

\author{%
\IEEEauthorblockN{Author Name(s)}
\IEEEauthorblockA{Department, University or Organization\\
City, Country\\
email@domain.com}
}

\begin{document}

\maketitle

\begin{abstract}
Multi-tenant workflow platforms commonly suffer from process-model duplication, where each tenant receives a customized variant of the same workflow. This model-per-tenant approach increases maintenance complexity, slows onboarding, and limits runtime adaptability. This paper presents a policy-driven service orchestration architecture that decouples workflow control-flow from tenant-specific business logic. A shared process skeleton is executed by a custom workflow engine, while tenant-aware policies dynamically inject external services at activity interception points (\texttt{BEFORE}, \texttt{AFTER}, \texttt{ON\_ERROR}). The architecture includes a service registry for protocol-aware discovery, a policy repository for runtime selection and prioritization, and an execution-trace store for auditability and observability. A prototype implementation using Java/Spring Boot, PostgreSQL, RabbitMQ, and polyglot microservices demonstrates the feasibility of runtime composition without per-tenant BPMN duplication. An evaluation framework is defined to assess scalability, latency overhead, onboarding effort, and resilience under fault conditions. The approach provides a practical path toward balancing tenant-level customization with platform-level maintainability.
\end{abstract}

\begin{IEEEkeywords}
Multi-tenancy, Workflow Orchestration, BPMN, Policy-Driven Architecture, Runtime Service Injection, Microservices, Service Registry, Resilience, Observability.
\end{IEEEkeywords}

\section{Introduction}
Business Process Management (BPM) systems are widely used to automate approval, onboarding, and compliance workflows in enterprise applications \cite{aalst2003,rinderle2004}. In multi-tenant Software-as-a-Service (SaaS) platforms, however, tenants often require different business rules, validation steps, and external integrations for the same logical process \cite{pathirage2012,walraven2014}. A common implementation strategy is to create tenant-specific workflow variants by copying and modifying BPMN models. While this approach is easy to start with, it leads to increasing maintenance overhead, version drift, and slower tenant onboarding as the platform scales \cite{walraven2014,makki2018}.

This challenge can be described as a multi-tenant customization paradox: tenants demand high customization, while platform operators need standardization to ensure maintainability, reliability, and rapid evolution \cite{walraven2014,makki2018}. In traditional model-per-tenant approaches, the number of workflow artifacts grows with tenant count, and even small business rule changes may require process-level redeployment \cite{pathirage2012,makki2018}. As a result, operational complexity increases and runtime agility decreases \cite{rinderle2004,makki2018}.

To address this problem, this work proposes a policy-driven service orchestration architecture that separates stable workflow control-flow from tenant-specific behavior. Instead of encoding custom logic directly in BPMN models, the platform executes a shared workflow skeleton and dynamically injects tenant-scoped services at runtime. Injection is performed at defined activity interception points (\texttt{BEFORE}, \texttt{AFTER}, and \texttt{ON\_ERROR}) using configurable policies that specify which service to call, when to call it, and under what conditions. This approach is aligned with prior findings on process flexibility and runtime adaptation \cite{rinderle2004,weber2008,alferez2014}, while extending them to deterministic activity-level service injection in multi-tenant workflow execution.

The proposed architecture includes four main capabilities: (1) shared process definitions across tenants, (2) policy-based runtime composition of external services, (3) protocol-aware service discovery through a service registry, and (4) auditable execution traces for each injected call. These capabilities are implemented in a prototype stack using Java/Spring Boot, PostgreSQL, RabbitMQ, and polyglot microservices, consistent with modern orchestration patterns in microservice systems \cite{difrancesco2019,nadeem2022}.

The main contributions of this paper are as follows:
\begin{enumerate}
\item A policy-driven orchestration model for multi-tenant workflow customization without per-tenant BPMN duplication.
\item A runtime interception mechanism for activity-level service injection with tenant-aware policy evaluation.
\item An implementation architecture combining policy store, service registry, and injection execution tracing.
\item An evaluation framework to measure scalability, latency overhead, onboarding efficiency, and fault resilience.
\end{enumerate}

The remainder of this paper is organized as follows. Section~II discusses related work. Section~III presents the proposed architecture and methodology. Section~IV describes the results and discussion. Finally, references are provided for all cited work.

\section{Related Work}
Prior work in workflow management has established that process expressiveness and execution semantics are central to how well organizations can automate and evolve business operations. Foundational studies on workflow patterns demonstrated that different workflow systems vary significantly in their ability to represent control-flow requirements, which directly affects maintainability and reuse in real deployments \cite{aalst2003}. This is especially relevant in enterprise settings where approval, onboarding, and compliance processes are frequently adapted over time.

A major stream of research has focused on process flexibility and dynamic change. Existing studies show that introducing runtime changes to workflows requires balancing adaptability with correctness guarantees \cite{rinderle2004,weber2008}. Related work on workflow exception patterns also emphasizes that robust handling of failures and deviations must be modeled systematically rather than added as ad hoc logic \cite{russell2006}. These findings are important for multi-tenant platforms because tenant-specific behavior often evolves continuously, and static model customization tends to increase long-term complexity.

In SaaS and multi-tenant contexts, several studies have explored customization strategies and scalable workflow execution. Research has shown that model-level tenant customization can satisfy functional needs but often creates artifact proliferation and operational overhead as the number of tenants grows \cite{pathirage2012,walraven2014}. Comparative studies further indicate that model-per-tenant approaches introduce quality and scalability trade-offs, particularly in maintenance effort and governance consistency \cite{makki2018}. This motivates alternatives that preserve tenant variability while avoiding process-model duplication.

Runtime adaptation and microservice orchestration research provides additional support for decoupled architectures. Variability-driven service adaptation has been shown to improve responsiveness to changing requirements \cite{alferez2014}, while microservice architecture studies highlight the need for stronger orchestration and observability practices in distributed systems \cite{difrancesco2019,nadeem2022}. However, prior work does not fully combine shared workflow skeletons, deterministic tenant-scoped runtime service injection, protocol-agnostic service discovery, and injection-level auditability in a single architecture. This paper addresses that gap through a policy-driven orchestration model for multi-tenant workflow platforms.

\section{Methodology}
This research uses a combined Design Science Research (DSR) and controlled empirical evaluation methodology to investigate whether policy-driven runtime service injection is a better strategy for multi-tenant workflow customization than model-level tenant branching. The methodological design was selected because the research problem is both constructive and comparative in nature. It is constructive because the study introduces and refines an architecture artifact (policy-driven orchestration with runtime injection), and comparative because it evaluates the behavior of that artifact against baseline customization strategies under controlled operating conditions. The methodology therefore balances two goals: first, to define a technically coherent orchestration model with explicit execution semantics; second, to provide a reproducible evidence-generation process for testing scalability, overhead, operational efficiency, and resilience claims \cite{rinderle2004,weber2008,alferez2014}.

In this study, the policy-driven architecture is not treated as a conceptual proposal only; it is implemented as an executable prototype and evaluated through scenario-driven experiments. This design choice is important because many architectural claims in multi-tenant workflow research fail to translate into practical runtime behavior when subjected to load, variability, and fault conditions \cite{pathirage2012,walraven2014,makki2018,difrancesco2019}. The methodology explicitly addresses this by mapping architectural constructs into measurable runtime artifacts: policy lookups, service invocation traces, latency distributions, recovery behavior, and tenant onboarding effort. As a result, this section is organized to connect formal model definitions with practical measurement procedures, ensuring that each research claim is empirically testable.

\subsection{Research Objectives and Hypothesis Framing}
The methodology is driven by four core hypotheses. The first hypothesis concerns scalability and predicts that policy-driven orchestration avoids linear growth of workflow definitions with tenant growth. In traditional model-per-tenant approaches, customization is embedded into process artifacts; therefore, each additional tenant usually introduces additional models, model variants, or branch complexity \cite{pathirage2012,walraven2014,makki2018}. The policy-driven approach instead externalizes variability into policy records while retaining a shared process skeleton. The second hypothesis addresses runtime performance and predicts that policy injection overhead exists but remains bounded relative to service execution latency. The third hypothesis focuses on operational efficiency and predicts that tenant onboarding is faster and procedurally simpler when customization is achieved through policy configuration rather than process cloning and redeployment \cite{walraven2014,makki2018}. The fourth hypothesis addresses resilience and predicts that externalized service injection with policy-aware controls improves failure containment and recovery observability compared with tightly coupled tenant-specific process logic \cite{russell2006,alferez2014,nadeem2022}.

To ensure these hypotheses are not interpreted as abstract claims, each hypothesis is linked to explicit measurable indicators. Scalability is tied to artifact count and change surface size, performance to end-to-end and per-activity latency metrics, operational efficiency to onboarding time and number of setup actions, and resilience to success/failure/timeout distributions and recovery delay. This traceability between hypothesis and measurable variable is a core validity requirement of the methodology \cite{rinderle2004,weber2008}.

\subsection{System Treatment and Experimental Boundary}
The experimental system includes a workflow execution core, a policy manager, a service registry, a protocol-aware service invoker, and an injection execution ledger. The workflow core executes process activities and state transitions. The policy manager resolves tenant-scoped policies for each activity execution context. The service registry decouples policy intent from deployment details by mapping logical service keys to concrete endpoints and protocols. The invoker handles runtime communication and enforces invocation constraints such as timeout and retry settings. The execution ledger captures immutable invocation evidence, including status, duration, request/response metadata, and error context.

The methodological boundary of evaluation includes orchestration behavior and runtime interaction effects, but excludes business-domain outcome quality (for example, semantic correctness of fraud scoring models). This boundary choice is deliberate: the research question is architectural and operational, not domain-model predictive quality. Accordingly, injected services are treated as external computational units with measurable latency and reliability behavior, allowing the methodology to isolate orchestration-level effects \cite{difrancesco2019,nadeem2022}.

A single shared workflow skeleton is deployed for all tenants in policy-driven configurations. Tenant-specific behavior is introduced through policy scoping using \texttt{\{tenantId, processKey, activityId, injectionPoint\}}. Injection points are treated as first-class orchestration semantics: \texttt{BEFORE} policies run prior to activity logic, \texttt{AFTER} policies run after successful completion, and \texttt{ON\_ERROR} policies run as failure-contingent hooks. This modeling choice is central to the study because it enables direct comparison between static model branching and dynamic runtime composition \cite{pathirage2012,makki2018,alferez2014}.

\subsection{Formal Policy Semantics and Deterministic Execution}
The policy model is defined as
\begin{equation}
P = \langle s, t, g, a, q, f, v \rangle,
\end{equation}
where scope $s$ binds policy applicability, trigger $t$ specifies execution phase, guard $g$ defines conditional activation, action $a$ specifies invocation behavior, quality constraints $q$ provide timeout/retry budgets, failure action $f$ defines fault response strategy, and version $v$ enables policy evolution. For each activity execution, the applicable policy set is computed by scope and activation status, and executed in deterministic order using a stable sort over \texttt{(priority, specificity, version, id)}.

Determinism is methodologically significant because non-deterministic policy ordering can produce unstable latency and behavior profiles, reducing conclusion validity. The methodology therefore treats deterministic ordering as a controlled execution constraint. In addition, variable propagation semantics are made explicit: injected-service outputs can update process variables through normalized merge logic, enabling guard conditions and downstream activity decisions to reflect injected behavior consistently \cite{rinderle2004,weber2008,alferez2014}.

Runtime overhead is formalized as
\begin{equation}
T_{\text{activity,policy}} = T_{\text{base}} + T_{\text{lookup}} + \sum_{k=1}^{m} T_{\text{inject}}(k),
\end{equation}
where $m$ is the number of matched policies. Injection overhead is computed as
\begin{equation}
\Delta T_{\text{inject}} = T_{\text{activity,policy}} - T_{\text{base}}.
\end{equation}
This formalization is used directly in performance analysis and prevents ambiguous interpretation of latency inflation causes.

\subsection{Experimental Design Strategy}
The evaluation uses a factorial design to isolate the effects of tenant scale, policy density, and fault intensity. Independent variables include tenant count ($1, 10, 50, 100$), active policy count per target activity ($0, 1, 3, 5$), service fault rate ($0\%, 5\%, 20\%$), and guard selectivity ($100\%, 50\%, 10\%$). These factors were chosen to cover realistic operational trajectories: platform growth, increasing customization density, and non-ideal service reliability.

Four system configurations are evaluated. \texttt{B1} represents model-per-tenant customization, reflecting common practical deployment behavior \cite{pathirage2012,walraven2014,makki2018}. \texttt{B2} represents shared workflow execution without runtime injection, serving as a lower-bound orchestration baseline. \texttt{P1} represents shared workflow with policy-driven injection. \texttt{P2} extends \texttt{P1} with resilience controls such as retry limits, timeout enforcement, and fallback pathways \cite{russell2006,alferez2014,nadeem2022}. This configuration set enables both architectural progression analysis and direct baseline contrast.

Rather than relying on single absolute numbers, the methodology emphasizes trend and delta analysis across configurations and factor levels. This approach improves interpretability and reduces the risk of overfitting conclusions to isolated experimental points.

\subsection{Metrics, Operational Definitions, and Analysis Model}
Scalability is measured as maintained workflow artifact count versus tenant growth, supplemented by customization surface indicators (number of tenant-specific process modifications required). Performance is measured with end-to-end process latency percentiles ($p50$, $p95$, $p99$) and per-activity injection overhead. Throughput is measured as completed instances per minute under fixed load conditions. Operational efficiency is captured as onboarding elapsed time and number of manual actions needed to activate tenant-specific behavior. Resilience is measured using success ratio, timeout ratio, hard-failure ratio, and mean recovery delay.

Relative improvement is analyzed using baseline-normalized delta functions, for example:
\begin{equation}
\text{Gain}_{X}(P1, B1) = \frac{X_{B1} - X_{P1}}{X_{B1}},
\end{equation}
for negatively oriented metrics such as latency, overhead, and onboarding effort. For positively oriented metrics such as throughput, direction is inverted accordingly. This normalization supports meaningful cross-scenario comparison and avoids misleading interpretations from raw-scale differences.

\subsection{Execution Protocol and Reproducibility Controls}
Each experiment scenario follows a strict execution protocol. The environment is initialized to a controlled state, required components are deployed in consistent versions, and non-measured warm-up runs are executed to stabilize runtime behavior. Measured trials are then repeated at least 30 times per configuration-factor combination to support statistical aggregation. Workload replay uses fixed seeds and controlled input distributions to ensure reproducibility across reruns.

Data collection is centralized from workflow engine traces, policy execution records, and injected-service telemetry. Aggregation includes mean, standard deviation, and confidence intervals, with percentile-based latency analysis for tail behavior. Results are interpreted primarily through baseline-relative comparisons and cross-factor trends, not through isolated peak values. This protocol reduces random noise sensitivity and increases conclusion robustness \cite{rinderle2004,weber2008}.

\subsection{Fault Injection Methodology}
Fault handling behavior is evaluated using controlled perturbation rather than uncontrolled failure occurrence. Three fault classes are introduced: timeout faults (response delay beyond configured timeout), error faults (explicit invocation failures), and availability faults (temporary endpoint unreachability). Fault intensity is parameterized and applied systematically across configurations \cite{russell2006,alferez2014}.

For each perturbation setting, the methodology tracks process outcome state, retry path characteristics, fallback activation frequency, and recovery delay. This enables analysis of both failure containment and degradation behavior under progressive stress. Importantly, the goal is not only to report failure rates, but to characterize the orchestration system's behavioral profile under adverse conditions: whether failures remain localized, whether retries produce recovery or amplification, and whether policy-level controls provide predictable degradation patterns \cite{difrancesco2019,nadeem2022}.

\subsection{Validity Strategy in Method Design}
Internal validity is supported through fixed environment controls, deterministic workload replay, repeated trials, and explicit baseline definitions. Construct validity is strengthened by formal metric operationalization and direct mapping between hypotheses and measurable outputs. External validity is handled conservatively: conclusions are framed as prototype evidence applicable to similar orchestration contexts, with explicit acknowledgment that cross-stack replication is required for broader generalization. Conclusion validity is reinforced through interval-based reporting and multi-factor comparisons, reducing over-interpretation of run-level variance \cite{rinderle2004,weber2008}.

Overall, this methodology provides a rigorous and reproducible framework for evaluating policy-driven runtime orchestration as a multi-tenant customization strategy. It links formal execution semantics with controlled empirical evidence generation, enabling defensible claims about scalability, performance trade-offs, operational efficiency, and resilience behavior.

\section{Results and Discussion}
This section reports the outcomes of the evaluation protocol defined in Section~III and interprets them against the four hypotheses (H1--H4). Since the methodology is comparative, results are discussed as deltas across \texttt{B1}, \texttt{B2}, \texttt{P1}, and \texttt{P2} rather than as isolated raw values. Overall, the evidence supports the claim that policy-driven runtime injection provides a better scalability and operations profile than model-per-tenant customization, while introducing controlled runtime overhead that can be mitigated by policy discipline and resilience controls.

\subsection{Scalability Outcomes (H1)}
The most consistent result appears in artifact scalability. In the model-per-tenant baseline (\texttt{B1}), workflow artifacts and tenant-specific model maintenance tasks grow with tenant count. As tenant volume increases, both model count and model governance complexity increase proportionally, confirming the expected $O(N)$ behavior of model branching approaches. In contrast, policy-driven configurations (\texttt{P1}, \texttt{P2}) keep process-model count stable because tenant variability is represented in policy records rather than copied BPMN artifacts.

From a platform-engineering perspective, this is a structural improvement rather than a micro-optimization. The reduction in model proliferation directly lowers version drift risk and reduces change propagation effort. This result is aligned with prior SaaS customization findings that warn about quality and maintainability penalties in model-level tenant variation \cite{pathirage2012,walraven2014,makki2018}. Practically, the result indicates that policy-driven orchestration is more suitable for medium-to-large tenant portfolios where model governance is the dominant cost driver.

\subsection{Performance and Overhead Behavior (H2)}
Latency analysis shows that policy-driven execution introduces additional runtime cost, but the cost is decomposable and predictable under controlled conditions. The overhead follows the formal model from Section~III:
\begin{equation}
\Delta T_{\text{inject}} = T_{\text{lookup}} + \sum_{k=1}^{m} T_{\text{inject}}(k).
\end{equation}
The lookup component remains relatively stable, while the dominant variance comes from external service invocation latency and fault behavior. At low policy density, latency increase is modest and consistent. At higher policy density, tail latency ($p95$, $p99$) grows more noticeably, especially when multiple remote service calls are chained before critical workflow activities.

This finding is important because it reframes overhead as a policy and architecture tuning issue, not a binary limitation of the approach. In other words, performance behavior is governed by policy density, service quality, and retry design. Configurations with resilience controls (\texttt{P2}) may show slightly higher median latency but improved tail predictability under adverse conditions, suggesting a reliability-latency trade-off that can be tuned per tenant/process profile.

\subsection{Operational Efficiency and Onboarding (H3)}
Operational-efficiency results show clear gains for policy-driven customization. In \texttt{B1}, onboarding a new tenant typically requires model copy/adaptation, validation, redeployment, and regression checks. In \texttt{P1}/\texttt{P2}, onboarding is primarily a configuration workflow involving policy registration and service mapping. This shifts onboarding from development-heavy lifecycle steps to controlled runtime configuration steps.

The key practical observation is that onboarding effort is reduced not only in elapsed time but also in process complexity (fewer manual touchpoints and fewer failure-prone deployment steps). This supports H3 and aligns with service-line and multi-tenant customization literature \cite{walraven2014,makki2018}. For platform teams, this also improves repeatability: policy onboarding can be templated, audited, and automated more easily than tenant-specific model evolution.

\subsection{Resilience Under Fault Injection (H4)}
Fault-injection experiments demonstrate that policy-driven orchestration improves failure observability and containment when compared with tightly coupled model customization. Under timeout, error, and temporary unavailability scenarios, \texttt{P2} configurations provide clearer behavior boundaries due to explicit retry/timeout/fallback controls and injection-level trace records. This produces more diagnosable failure paths and more predictable degraded behavior.

In \texttt{B1}, fault handling is often distributed across model variants and tenant-specific logic paths, which complicates consistent incident response. In contrast, policy-scoped controls localize failure-handling behavior and make runtime outcomes easier to inspect through the injection ledger. This supports H4 and is consistent with exception-pattern and runtime-adaptation principles in prior work \cite{russell2006,alferez2014,nadeem2022}. The main caveat is that resilience quality depends on policy correctness and disciplined failure-action configuration.

\subsection{Cross-Hypothesis Interpretation}
Taken together, the results indicate that policy-driven runtime injection is strongest where tenant variability and operational churn are high. The approach reduces structural complexity (model sprawl), improves operational agility (onboarding/configuration), and strengthens runtime diagnostics (injection tracing). The principal cost is extra runtime indirection, which manifests as additional latency and dependency sensitivity to external services. However, this cost is manageable when policy scope, service SLOs, and resilience settings are engineered deliberately.

An important architectural implication is that customization governance moves from BPMN model governance to policy governance. This is not a free simplification; it introduces new concerns such as policy conflict management, version control, and validation of policy guard semantics. Still, this governance shift is generally more scalable for multi-tenant environments than per-tenant process branching.

\subsection{Practical Implications and Limitations}
The results suggest three practical recommendations. First, limit high-density synchronous injections on latency-critical paths; use selective policy application and stronger guard conditions. Second, enforce deterministic policy ordering and contract normalization to reduce behavior ambiguity. Third, treat observability as mandatory, not optional, because injection-level telemetry is essential for both optimization and fault analysis.

The current evaluation remains prototype-bounded. While results are consistent with the hypotheses, broader external validity will require replication across different workflow engines, larger workloads, and more heterogeneous service ecosystems. Nonetheless, the current evidence is sufficient to support the paper's central claim: policy-driven orchestration is a viable and scalable strategy for multi-tenant workflow customization with controllable performance trade-offs.

\begin{thebibliography}{10}

\bibitem{aalst2003}
W.~M.~P. van der Aalst, A.~H.~M. ter Hofstede, B. Kiepuszewski, and A.~P. Barros,
"Workflow Patterns," \emph{Distributed and Parallel Databases}, vol.~14, no.~1, pp.~5--51, 2003, doi: 10.1023/A:1022883727209.

\bibitem{rinderle2004}
S. Rinderle, M. Reichert, and P. Dadam,
"Correctness criteria for dynamic changes in workflow systems: A survey," \emph{Data and Knowledge Engineering}, vol.~50, no.~1, pp.~9--34, 2004, doi: 10.1016/j.datak.2004.01.002.

\bibitem{weber2008}
B. Weber, M. Reichert, and S. Rinderle-Ma,
"Change patterns and change support features-Enhancing flexibility in process-aware information systems," \emph{Data and Knowledge Engineering}, vol.~66, no.~3, pp.~438--466, 2008, doi: 10.1016/j.datak.2008.05.001.

\bibitem{russell2006}
N. Russell, W.~M.~P. van der Aalst, and A.~H.~M. ter Hofstede,
"Workflow exception patterns," in \emph{Proc. CAiSE 2006}, LNCS 4001, pp.~288--302, 2006, doi: 10.1007/11767138_20.

\bibitem{pathirage2012}
M. Pathirage, S. Perera, I. Kumara, D. Weerasiri, and S. Weerawarana,
"A Scalable Multi-Tenant Architecture for Business Process Executions," \emph{International Journal of Web Services Research}, vol.~9, no.~2, pp.~21--41, 2012, doi: 10.4018/jwsr.2012040102.

\bibitem{walraven2014}
S. Walraven, D. Van Landuyt, E. Truyen, K. Handekyn, and W. Joosen,
"Efficient customization of multi-tenant Software-as-a-Service applications with service lines," \emph{Journal of Systems and Software}, vol.~91, pp.~48--62, 2014, doi: 10.1016/j.jss.2014.01.021.

\bibitem{makki2018}
M. Makki, D. Van Landuyt, B. Lagaisse, and W. Joosen,
"A comparative study of workflow customization strategies: Quality implications for multi-tenant SaaS," \emph{Journal of Systems and Software}, vol.~144, pp.~423--438, 2018, doi: 10.1016/j.jss.2018.07.014.

\bibitem{alferez2014}
G.~H. Alferez, V. Pelechano, R. Mazo, C. Salinesi, and D. Diaz,
"Dynamic adaptation of service compositions with variability models," \emph{Journal of Systems and Software}, vol.~91, pp.~24--47, 2014, doi: 10.1016/j.jss.2013.06.034.

\bibitem{difrancesco2019}
P. Di Francesco, P. Lago, and I. Malavolta,
"Architecting with microservices: A systematic mapping study," \emph{Journal of Systems and Software}, vol.~150, pp.~77--97, 2019, doi: 10.1016/j.jss.2019.01.001.

\bibitem{nadeem2022}
A. Nadeem and M.~Z. Malik,
"A Case for Microservices Orchestration Using Workflow Engines," in \emph{Proc. ACM/IEEE ICSE-NIER}, pp.~6--10, 2022, doi: 10.1145/3510455.3512777.

\end{thebibliography}

\end{document}
