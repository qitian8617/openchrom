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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

public class ChromatogramOpenLimit_1_Test {

	@Test
	public void emptyLaunchFrameDoesNotCount() {

		List<String> tabs = new ArrayList<>();
		tabs.add(ChromatogramOpenLimit.EMPTY_HOME_PART_ID);
		assertEquals(0, ChromatogramOpenLimit.count(tabs));
		assertFalse(ChromatogramOpenLimit.countsAsOpenChromatogram(ChromatogramOpenLimit.EMPTY_HOME_PART_ID));
		assertTrue(ChromatogramOpenLimit.countsAsOpenChromatogram(ChromatogramOpenLimit.EDITOR_PART_ID));
	}

	@Test
	public void twentyOpenTabsAreAllowedAndTheNextIsRefused() {

		List<String> tabs = new ArrayList<>();
		tabs.add(ChromatogramOpenLimit.EMPTY_HOME_PART_ID);
		for(int i = 0; i < ChromatogramOpenLimit.MAX_OPEN; i++) {
			assertTrue(ChromatogramOpenLimit.allowsAnother(ChromatogramOpenLimit.count(tabs)));
			tabs.add(ChromatogramOpenLimit.EDITOR_PART_ID);
		}
		assertEquals(ChromatogramOpenLimit.MAX_OPEN, ChromatogramOpenLimit.count(tabs));
		assertFalse(ChromatogramOpenLimit.allowsAnother(ChromatogramOpenLimit.count(tabs)));
		assertEquals("\u5f53\u524d\u5df2\u6253\u5f00 20 \u4e2a\u8c31\u56fe\u6587\u4ef6\uff0c\u8bf7\u5148\u5173\u95ed\u5176\u4e2d\u4e00\u4e9b\u540e\u518d\u6253\u5f00\u65b0\u7684\u3002", ChromatogramOpenLimit.PROMPT);
		assertEquals(ChromatogramOpenLimit.MAX_OPEN, ChromatogramOpenLimit.count(tabs));
	}

	@Test
	public void closingOneTabAllowsAnotherOpen() {

		List<String> tabs = new ArrayList<>();
		for(int i = 0; i < ChromatogramOpenLimit.MAX_OPEN; i++) {
			tabs.add(ChromatogramOpenLimit.EDITOR_PART_ID);
		}
		assertFalse(ChromatogramOpenLimit.allowsAnother(ChromatogramOpenLimit.count(tabs)));
		tabs.remove(0);
		assertEquals(19, ChromatogramOpenLimit.count(tabs));
		assertTrue(ChromatogramOpenLimit.allowsAnother(ChromatogramOpenLimit.count(tabs)));
		tabs.add(ChromatogramOpenLimit.EDITOR_PART_ID);
		assertEquals(20, ChromatogramOpenLimit.count(tabs));
		assertFalse(ChromatogramOpenLimit.allowsAnother(ChromatogramOpenLimit.count(tabs)));
	}

	@Test
	public void aLiveTabCountsAsOneOpenChromatogram() {

		List<String> tabs = new ArrayList<>();
		tabs.add(ChromatogramOpenLimit.EMPTY_HOME_PART_ID);
		tabs.add(ChromatogramOpenLimit.EDITOR_PART_ID);
		assertEquals(1, ChromatogramOpenLimit.count(tabs));
	}
}
