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
 * Operator view of the chromatogram signal. Stored scans stay the instrument
 * float written into the file. That float has no separate millivolt-to-picoampere
 * gain in this product, so the chart and the live status show the same number
 * as picoamperes. Changing the label does not rewrite the file.
 */
public final class ChromatogramSignalDisplay {

	public static final String AXIS_TITLE = "\u5f3a\u5ea6 [pA]";
	/** Written onto the chromatogram so ChemClipse does not append mV or μV. */
	public static final String UNIT = "pA";
	/** Device sample clock. One point every 100 ms unless a run says otherwise. */
	public static final int SAMPLE_INTERVAL_MS = 100;
	/**
	 * First live window. The product has no other picoampere full scale.
	 * A quieter trace stays inside it; a larger one expands and does not shrink.
	 */
	public static final float INITIAL_PA = 50f;
	/** Stored sample to displayed pA. One, because no gain is recorded. */
	public static final float STORED_TO_PA = 1f;

	private ChromatogramSignalDisplay() {
	}

	public static float toPicoampere(float stored) {

		if(!Float.isFinite(stored)) {
			return 0f;
		}
		return stored * STORED_TO_PA;
	}
}
