# Section II — Related Work (DRAFT)

## II. RELATED WORK

The challenge of multi-tenancy in SaaS has been studied across multiple architectural dimensions. Chong and Carraro [1] establish a maturity model for SaaS in which the highest levels require a shared application instance serving all tenants from a single codebase. Bezemer and Zaidman [2] identify variability management as the primary driver of long-term complexity in such platforms, demonstrating that tenant-specific customization requirements create maintenance overhead that grows proportionally with tenant count. Kabbedijk and Jansen [3] formalize variability patterns for multi-tenant systems, distinguishing between configuration-time and runtime customization mechanisms. Nguyen et al. [4] formalize this with MiSC-Cloud, a non-intrusive framework where tenant-specific customization logic is encapsulated in isolated microservices invoked via authorized API calls. While this achieves strong fault isolation, the framework exhibits two key limitations: it relies on synchronous API calls that create performance bottlenecks at scale, and it requires every customization point to be pre-exposed through the main product's API. Critically, the framework does not include a validation layer to reject unauthorized or version-incompatible customization requests before they reach the backend services.

At the infrastructure perimeter, API gateways have evolved into policy enforcement points capable of early-stage request validation [5]. The Open Policy Agent (OPA) and its Rego language have emerged as the standard for decoupling authorization logic from application code through declarative, version-controlled policies [6]. Mao et al. [5] demonstrate OPA integration in a multi-tenant gateway processing 14 million daily calls, achieving tenant-aware access control through a five-layer security policy chain. However, their work focuses on identity-based access control (RBAC/ABAC); the application of policy-as-code engines to validate tenant-specific *customization entitlements*—determining whether a tenant is authorized for a specific behavioral override on a given endpoint and API version—remains unexplored.

For backend extensibility, Aspect-Oriented Programming (AOP) has been established as an effective technique for separating cross-cutting concerns from core business logic [7]. However, its application in multi-tenant systems has been limited to traditional concerns such as logging and security enforcement. The use of AOP to intercept and redirect method execution to tenant-specific override implementations—with formalized execution modes and fallback policies—has not been investigated. Separately, feature toggle systems have become the de facto mechanism for managing behavioral variability in SaaS [8], but empirical evidence confirms that toggle maintenance overhead scales linearly with feature count, creating fragile interdependencies across deployment pipelines [8].

At the presentation layer, micro-frontend architectures decompose monolithic user interfaces into independently deployable units [9]. Webpack Module Federation enables runtime component sharing without full application rebuilds [10]. Empirical studies in regulated financial environments demonstrate significant performance improvements from federated micro-frontend adoption, including reductions in deployment time and per-tenant resource consumption [10]. However, existing implementations rely on build-time configuration of remote module endpoints, coupling the number of deployment targets to the tenant count. The application of manifest-driven runtime composition—where a metadata service determines which UI components to load for each tenant without any hardcoded references—has not been addressed in the literature.

The gap in existing work is the absence of an integrated architecture that applies metadata-driven declarative patterns consistently across all three functional layers: validation at the network edge, behavioral extension in the backend, and runtime UI composition at the presentation layer. This paper addresses this gap through a unified approach that utilizes a single binding registry to orchestrate the full customization lifecycle.


## REFERENCES (IEEE Format)

[1] F. Chong and G. Carraro, "Architecture strategies for catching the long tail," Microsoft Corp., Redmond, WA, USA, Tech. Rep., 2006.

[2] C. P. Bezemer and A. Zaidman, "Multi-tenant SaaS applications: Maintenance dream or nightmare?," in Proc. 14th Eur. Conf. Softw. Maintenance Reeng. (CSMR), 2010, pp. 88–92.

[3] J. Kabbedijk and S. Jansen, "Variability in multi-tenant environments: Architectural design patterns from industry," in Proc. Int. Conf. Softw. Bus. (ICSOB), Lecture Notes in Computer Science, vol. 6999, 2011, pp. 151–160, doi: 10.1007/978-3-642-21544-5_13.

[4] P. H. Nguyen, H. Song, F. Chauvel, R. Muller, S. Boyar, and E. Levin, "Using microservices for non-intrusive customization of multi-tenant SaaS," in Proc. 27th ACM Joint Meeting Eur. Softw. Eng. Conf. Symp. Found. Softw. Eng. (ESEC/FSE), 2019, pp. 905–915, doi: 10.1145/3338906.3340452.

[5] Y. Mao, X. Ma, and J. Li, "Research on API security gateway and data access control model for multi-tenant full-stack systems," Preprints, 2025.

[6] R. Bálint and G. Püspök, "Evaluation of the Open Policy Agent," in Proc. 13th Joint Conf. Math. Comput. Sci. (MaCS), 2018.

[7] G. Kiczales, J. Lamping, A. Mendhekar, C. Maeda, C. V. Lopes, J.-M. Loingtier, and J. Irwin, "Aspect-oriented programming," in Proc. 11th Eur. Conf. Object-Oriented Program. (ECOOP), Lecture Notes in Computer Science, vol. 1241, 1997, pp. 220–242, doi: 10.1007/3-540-63089-9_21.

[8] R. Mahdavi-Hezaveh, J. Dremann, and L. Williams, "Software development with feature toggles: Practices used by practitioners," Empirical Softw. Eng., vol. 26, no. 1, 2021, doi: 10.1007/s10664-020-09901-z.

[9] S. Peltonen, L. Mezzalira, and D. Taibi, "Motivations, benefits, and issues for adopting micro-frontends: A multivocal literature review," Inf. Softw. Technol., vol. 136, 2021, Art. no. 106571, doi: 10.1016/j.infsof.2021.106571.

[10] "Scaling secure fintech applications with micro frontends: A case study in regulated environments," IEEE Access, 2024.
