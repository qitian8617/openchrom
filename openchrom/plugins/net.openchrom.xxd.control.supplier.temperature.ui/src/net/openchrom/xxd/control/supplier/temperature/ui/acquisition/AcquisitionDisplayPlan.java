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

import java.util.IdentityHashMap;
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
		synchronized(PLAN_LOCK) {
			activeAssigned = false;
			assignedChromatogram = null;
		}
	}

	public static void clearRun() {

		activeStopMs = 0;
	}

	public static int activeStopMs() {

		return activeStopMs;
	}

	/**
	 * The active plan is cleared when the run stops, before the chart's last
	 * paint. Each chromatogram keeps the plan it acquired with, by identity,
	 * so a later file does not inherit it and a stopped chart does not lose it.
	 */
	private static final Object PLAN_LOCK = new Object();
	private static final IdentityHashMap<Object, Integer> PLANS = new IdentityHashMap<>();
	private static boolean activeAssigned;
	private static Object assignedChromatogram;

	public static void rememberChromatogram(Object chromatogram, int plannedMs) {

		if(chromatogram == null || plannedMs <= 0) {
			return;
		}
		synchronized(PLAN_LOCK) {
			PLANS.put(chromatogram, Integer.valueOf(plannedMs));
			activeAssigned = true;
			assignedChromatogram = chromatogram;
		}
	}

	public static int stopMsFor(Object chromatogram) {

		if(chromatogram == null) {
			return activeStopMs();
		}
		synchronized(PLAN_LOCK) {
			Integer remembered = PLANS.get(chromatogram);
			int active = activeStopMs();
			if(remembered != null && (active <= 0 || chromatogram != assignedChromatogram)) {
				return remembered.intValue();
			}
			if(active > 0 && (!activeAssigned || chromatogram == assignedChromatogram)) {
				PLANS.put(chromatogram, Integer.valueOf(active));
				activeAssigned = true;
				assignedChromatogram = chromatogram;
				return active;
			}
			return remembered == null ? 0 : remembered.intValue();
		}
	}
}
