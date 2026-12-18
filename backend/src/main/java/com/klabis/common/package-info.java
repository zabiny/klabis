/**
 * Common shared infrastructure.
 *
 * <p>This package contains shared utilities and infrastructure used across all bounded contexts:
 * <ul>
 *   <li>Email services and templates</li>
 *   <li>Audit logging annotations and aspects</li>
 *   <li>Exception handling</li>
 *   <li>Common utilities</li>
 * </ul>
 *
 * <p><b>NOTE:</b> This is intentionally NOT a Spring Modulith module — it carries no
 * {@code @ApplicationModule} annotation, so with {@code detection-strategy: explicitly-annotated}
 * it is not detected as a module at runtime. This allows common types (EmailService, Auditable,
 * servlet filters, etc.) to be used across all modules without "non-exposed type" violations
 * and without being proxied by module-level instrumentation.
 *
 * <p>Because it is not a module, {@code common} must depend on no module: it never references a type of any
 * {@code com.klabis.<module>} package. Module-specific behaviour is plugged in through ports in the module's own
 * root package. Likewise, {@code *.infrastructure.restapi} packages of modules are module-private, and links to
 * another module's resources are built through that module's link ports or {@code MemberLinkContributor}.
 */
package com.klabis.common;
