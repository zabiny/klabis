/**
 * The only place that knows JobRunr. The engine calls the application and the application calls the engine, so the
 * whole package is one secondary adapter.
 */
@SecondaryAdapter
package com.klabis.common.scheduling.infrastructure.jobrunr;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
