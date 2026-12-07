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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class BaijiuEmptyChromatogramFrame_1_Test {

	@Test
	public void launchAxesUseTheMethodLengthOrThirtyMinutes() {

		assertEquals(19, BaijiuEmptyChromatogramFrame.runMinutes(19 * 60_000));
		assertEquals(30, BaijiuEmptyChromatogramFrame.runMinutes(0));
		assertEquals(1, BaijiuEmptyChromatogramFrame.runMinutes(1));
		assertEquals("\u65f6\u95f4 [min]", BaijiuEmptyChromatogramFrame.X_TITLE);
		assertTrue(BaijiuEmptyChromatogramFrame.Y_TITLE.contains("mV"));
		assertEquals(0d, BaijiuEmptyChromatogramFrame.Y_MIN);
		assertEquals(50d, BaijiuEmptyChromatogramFrame.Y_MAX);
	}
}
