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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class BaijiuEmptyChromatogramFrame_1_Test {

	@Test
	public void launchAxesUseTheMethodLengthOrThirtyMinutes() {

		assertEquals(19, BaijiuEmptyChromatogramFrame.runMinutes(19 * 60_000));
		assertEquals(30, BaijiuEmptyChromatogramFrame.runMinutes(0));
		assertEquals(1, BaijiuEmptyChromatogramFrame.runMinutes(1));
		assertEquals("\u65f6\u95f4 [min]", BaijiuEmptyChromatogramFrame.X_TITLE);
		assertTrue(BaijiuEmptyChromatogramFrame.Y_TITLE.contains("pA"));
		assertFalse(BaijiuEmptyChromatogramFrame.Y_TITLE.contains("mV"));
		assertEquals(0d, BaijiuEmptyChromatogramFrame.Y_MIN);
		assertEquals(50d, BaijiuEmptyChromatogramFrame.Y_MAX);
	}

	@Test
	public void launchStaysBlankUntilAFileOrRunOpens() throws Exception {

		String panels = java.nio.file.Files.readString(source("BaijiuHomePanels.java"));
		int start = panels.indexOf("static void showEmptyChromatogramFrame");
		assertTrue(start > 0);
		String frame = panels.substring(start, panels.indexOf("private static boolean hasBlankPane"));
		assertTrue(frame.contains("hasBlankPane(parent)"));
		assertTrue(frame.contains("BLANK_PANE"));
		assertFalse(frame.contains("BaijiuEmptyChromatogramCanvas"));
		assertFalse(frame.contains("CHROMATOGRAM_EMPTY_HINT"));
		String shell = java.nio.file.Files.readString(source("BaijiuShellParts.java"));
		int hide = shell.indexOf("void hideEmptyChromatogramHome");
		assertTrue(hide > 0);
		String hideBody = shell.substring(hide, shell.indexOf("selectionClearsHostedEditor"));
		assertTrue(hideBody.contains("createChromatogramEmptyState"));
		assertFalse(hideBody.contains("CHROMATOGRAM_EMPTY_HINT"));
	}

	private static java.nio.file.Path source(String name) {

		java.nio.file.Path dir = java.nio.file.Path.of("").toAbsolutePath();
		for(int i = 0; i < 8 && dir != null; i++) {
			java.nio.file.Path found = findNamed(dir, name);
			if(found != null) {
				return found;
			}
			dir = dir.getParent();
		}
		throw new AssertionError(name);
	}

	private static java.nio.file.Path findNamed(java.nio.file.Path root, String name) {

		java.nio.file.Path direct = root.resolve("openchrom/plugins");
		if(!java.nio.file.Files.isDirectory(direct)) {
			direct = root.resolve("plugins");
		}
		if(!java.nio.file.Files.isDirectory(direct)) {
			return null;
		}
		try(java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(direct, 8)) {
			return walk.filter(path -> path.getFileName().toString().equals(name)).findFirst().orElse(null);
		} catch(java.io.IOException e) {
			return null;
		}
	}
}
