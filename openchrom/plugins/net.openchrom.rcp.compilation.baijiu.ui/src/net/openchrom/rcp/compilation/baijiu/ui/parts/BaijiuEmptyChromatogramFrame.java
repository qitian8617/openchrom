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
 * Not drawn at launch. When a file or a run is on screen the chart uses
 * picoamperes. The first live window is 0–50 pA until the signal grows.
 */
public final class BaijiuEmptyChromatogramFrame {

	public static final String X_TITLE = "\u65f6\u95f4 [min]";
	public static final String Y_TITLE = "\u5f3a\u5ea6 [pA]";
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
