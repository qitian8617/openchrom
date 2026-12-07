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
 * At most {@link #MAX_OPEN} chromatogram editor tabs may be open for
 * browsing. The empty launch frame is not one of them. Refusing an open
 * does not close any tab that is already open.
 */
public final class ChromatogramOpenLimit {

	public static final int MAX_OPEN = 20;
	public static final String PROMPT = "\u5f53\u524d\u5df2\u6253\u5f00 20 \u4e2a\u8c31\u56fe\u6587\u4ef6\uff0c\u8bf7\u5148\u5173\u95ed\u5176\u4e2d\u4e00\u4e9b\u540e\u518d\u6253\u5f00\u65b0\u7684\u3002";
	/**
	 * Live and saved chromatogram tabs. Matches
	 * {@code ChromatogramEditorCSD.ID}.
	 */
	public static final String EDITOR_PART_ID = "org.eclipse.chemclipse.ux.extension.xxd.ui.part.chromatogramEditorCSD";
	/**
	 * Launch-time empty axes. Not a data file.
	 */
	public static final String EMPTY_HOME_PART_ID = "net.openchrom.rcp.compilation.baijiu.ui.part.chromatogramHome";

	private ChromatogramOpenLimit() {

	}

	public static boolean allowsAnother(int openCount) {

		return openCount < MAX_OPEN;
	}

	public static boolean countsAsOpenChromatogram(String elementId) {

		if(elementId == null || elementId.isBlank()) {
			return false;
		}
		if(EMPTY_HOME_PART_ID.equals(elementId)) {
			return false;
		}
		return EDITOR_PART_ID.equals(elementId) || elementId.startsWith(EDITOR_PART_ID + ".");
	}

	public static int count(Iterable<String> elementIds) {

		if(elementIds == null) {
			return 0;
		}
		int open = 0;
		for(String elementId : elementIds) {
			if(countsAsOpenChromatogram(elementId)) {
				open++;
			}
		}
		return open;
	}
}
