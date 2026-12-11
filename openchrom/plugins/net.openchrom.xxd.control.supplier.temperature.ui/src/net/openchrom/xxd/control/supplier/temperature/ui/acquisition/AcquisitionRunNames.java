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

/**
 * File stem for one acquisition. A ready sequence row wins. Otherwise the
 * operator sample name, otherwise {@code GC-FID}. The data directory is the
 * existing acquisition folder; this class does not choose a new path.
 */
public final class AcquisitionRunNames {

	public static final String DEFAULT_STEM = "GC-FID";

	private AcquisitionRunNames() {
	}

	public static String stem(String sequenceSampleName, String operatorSampleName) {

		String sequence = clean(sequenceSampleName);
		if(!sequence.isEmpty()) {
			return sequence;
		}
		String operator = clean(operatorSampleName);
		if(!operator.isEmpty()) {
			return operator;
		}
		return DEFAULT_STEM;
	}

	public static boolean shouldAutoStop(int retentionTimeMs, int plannedStopMs) {

		return plannedStopMs > 0 && retentionTimeMs >= plannedStopMs;
	}

	public static int emptyRunLengthMs(int plannedStopMs) {

		if(plannedStopMs > 0) {
			return plannedStopMs;
		}
		return 30 * 60_000;
	}

	private static String clean(String value) {

		if(value == null) {
			return "";
		}
		return AcquisitionChromatogramStore.sanitizeFileName(value);
	}
}
