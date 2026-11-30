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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.chemclipse.csd.model.implementation.ChromatogramCSD;
import org.junit.jupiter.api.Test;

import net.openchrom.xxd.control.supplier.temperature.ui.acquisition.LiveViewportPolicy.Window;

public class LiveViewportPolicy_1_Test {

	@Test
	public void zeroAnchoredCropIsNotAUserZoom() {

		Window negativeBaseline = new Window(18_000d, 69_000d, -800d, 0d);
		assertNull(LiveViewportPolicy.follow(negativeBaseline, 0, 69_000, -820f, -690f));
		Window picoampBaseline = new Window(18_000d, 69_000d, 0d, 40d);
		assertNull(LiveViewportPolicy.follow(picoampBaseline, 0, 69_000, 8f, 12f));
		assertTrue(LiveViewportPolicy.zeroAnchored(picoampBaseline, 8f, 12f));
	}

	@Test
	public void wholeRunFollowsTheDataAxis() {

		assertNull(LiveViewportPolicy.follow(new Window(0d, 600d, 0d, 40d), 0, 600, 8f, 12f));
		assertNull(LiveViewportPolicy.follow(new Window(0d, 600d, 8d, 12d), 0, 600, 8f, 12f));
		assertNull(LiveViewportPolicy.follow(null, 0, 600, 8f, 12f));
		assertNull(LiveViewportPolicy.follow(new Window(Double.NaN, 10d, 1d, 2d), 0, 600, 8f, 12f));
	}

	@Test
	public void secondRunTightPicoampWindowResetsToTheWholeRun() {

		Window cropped = new Window(16_200d, 33_000d, 3.38e-7d, 3.54e-7d);
		assertNull(LiveViewportPolicy.follow(cropped, 0, 33_000, 3.20e-7f, 3.54e-7f));
		assertFalse(LiveViewportPolicy.coversDataAxis(cropped, 3.20e-7f, 3.54e-7f));
	}

	@Test
	public void tightYThatMissesTheDataAxisIsNotAZoom() {

		assertNull(LiveViewportPolicy.follow(new Window(100d, 200d, 39d, 39.5d), 0, 600, 38f, 42f));
	}

	@Test
	public void xZoomSlidesWhenYStillCoversTheDataAxis() {

		Window followed = LiveViewportPolicy.follow(new Window(100d, 200d, 37d, 43d), 0, 600, 38f, 42f);
		assertNotNull(followed);
		assertEquals(500d, followed.xMin(), 0.001d);
		assertEquals(600d, followed.xMax(), 0.001d);
		assertEquals(37d, followed.yMin(), 0.001d);
		assertEquals(43d, followed.yMax(), 0.001d);
	}

	@Test
	public void zoomMayIncludeZeroWhenTheDataAxisDoes() {

		Window followed = LiveViewportPolicy.follow(new Window(100d, 200d, -1d, 5d), 0, 600, -0.2f, 5f);
		assertNotNull(followed);
		assertEquals(500d, followed.xMin(), 0.001d);
		assertEquals(-1d, followed.yMin(), 0.001d);
		assertFalse(LiveViewportPolicy.zeroAnchored(new Window(100d, 200d, -1d, 5d), -0.2f, 5f));
	}

	@Test
	public void previousGcFidTabIsNotTheNewRun() {

		ChromatogramCSD previous = new ChromatogramCSD();
		previous.setDataName("GC-FID");
		ChromatogramCSD next = new ChromatogramCSD();
		next.setDataName("GC-FID");
		assertEquals("GC-FID", next.getDataName());
		assertFalse(ChromatogramEditorNotifier.namesThisLiveChromatogram("GC-FID [CSD]", previous, next));
		assertTrue(ChromatogramEditorNotifier.namesThisLiveChromatogram("GC-FID [CSD]", next, next));
		assertTrue(ChromatogramEditorNotifier.namesThisLiveChromatogram("GC-FID [CSD]", null, next));
		assertFalse(ChromatogramEditorNotifier.namesThisLiveChromatogram("GC-FID_20261127_173259 [CSD]", null, next));
		assertFalse(ChromatogramEditorNotifier.namesThisLiveChromatogram("GC-FID [CSD]", next, null));
	}
}
