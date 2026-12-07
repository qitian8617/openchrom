/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.control.supplier.temperature.ui.acquisition;

import java.util.function.IntSupplier;

/**
 * Planned acquire length in milliseconds, captured when a run starts.
 * The plant shell installs the supplier from the loaded method run time.
 * Zero means no plan; the chart then uses a growing window.
 */
public final class AcquisitionDisplayPlan {

	private static volatile IntSupplier lookup = () -> 0;
	private static volatile int activeStopMs;

	private AcquisitionDisplayPlan() {
	}

	public static void setLookup(IntSupplier supplier) {

		lookup = supplier == null ? () -> 0 : supplier;
	}

	public static void captureForRun() {

		int ms = 0;
		try {
			ms = lookup.getAsInt();
		} catch(RuntimeException e) {
			ms = 0;
		}
		activeStopMs = Math.max(0, ms);
	}

	public static void clearRun() {

		activeStopMs = 0;
	}

	public static int activeStopMs() {

		return activeStopMs;
	}
}
