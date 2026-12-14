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
 */
package com.klabis.common;
