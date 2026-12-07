/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.rcp.compilation.baijiu.ui.parts;

/**
 * Axis frame shown before any chromatogram file or acquisition exists.
 * Signal unit matches the stored trace (mV). There is no empty-frame
 * full scale elsewhere, so Y is 0–50 mV until a run expands it.
 */
public final class BaijiuEmptyChromatogramFrame {

	public static final String X_TITLE = "\u65f6\u95f4 [min]";
	public static final String Y_TITLE = "\u5f3a\u5ea6 [mV]";
	public static final double Y_MIN = 0d;
	public static final double Y_MAX = 50d;
	public static final int DEFAULT_RUN_MIN = 30;

	private BaijiuEmptyChromatogramFrame() {
	}

	public static int runMinutes(int plannedStopMs) {

		if(plannedStopMs <= 0) {
			return DEFAULT_RUN_MIN;
		}
		int minutes = (int)Math.ceil(plannedStopMs / 60_000d);
		return Math.max(1, minutes);
	}
}
