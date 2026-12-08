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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * 方法 is its own page: component table and quantitative method, not the
 * shared calibration workbench.
 */
public class BaijiuMethodPackHomePart_1_Test {

	@Test
	public void methodPageIsItsOwnEditor() throws Exception {

		String partSource = Files.readString(source("net.openchrom.rcp.compilation.baijiu.ui/src/net/openchrom/rcp/compilation/baijiu/ui/parts/BaijiuMethodPackHomePart.java"));
		assertTrue(partSource.contains("createAnalysisPage"));
		assertTrue(partSource.contains("\"METHOD\""));
		String source = Files.readString(source("net.openchrom.xxd.processor.supplier.baijiu.ui/src/net/openchrom/xxd/processor/supplier/baijiu/ui/shell/BaijiuAnalysisShell.java"));
		int methodPage = source.indexOf("private Composite createMethodPage");
		int calibration = source.indexOf("private Composite createStandardCalibrationPage");
		assertTrue(methodPage > 0 && calibration > 0);
		String methodBody = source.substring(methodPage, source.indexOf("private Composite createMethodTab"));
		assertTrue(methodBody.contains("\\u5b9a\\u91cf\\u65b9\\u6cd5"));
		assertTrue(methodBody.contains("\\u5185\\u6807"));
		assertFalse(methodBody.contains("\\u6f14\\u793a\\u4e09\\u70b9"));
		assertFalse(methodBody.contains("\\u7532\\u9187"));
		String calibrationBody = source.substring(calibration, source.indexOf("private Composite createMultipointTab"));
		assertTrue(calibrationBody.contains("\\u8ba1\\u7b97\\u6821\\u6b63\\u56e0\\u5b50"));
		assertTrue(calibrationBody.contains("\\u7528\\u6863\\u8ba1\\u7b97\\u5de5\\u4f5c\\u66f2\\u7ebf"));
		assertFalse(calibrationBody.contains("\\u6f14\\u793a\\u4e09\\u70b9"));
		String home = Files.readString(source("net.openchrom.rcp.compilation.baijiu.ui/src/net/openchrom/rcp/compilation/baijiu/ui/parts/BaijiuAnalysisHomePart.java"));
		assertTrue(home.contains("CALIBRATE"));
		assertTrue(home.contains("RESULT"));
		assertFalse(home.contains("selectAnalysisTab"));
		int single = source.indexOf("private void createSinglePage");
		assertTrue(single > 0);
		String singleBody = source.substring(single, source.indexOf("private void createWorkflowHeader"));
		assertTrue(singleBody.contains("new GridData(SWT.FILL, SWT.FILL, true, true)"));
		String methodPart = Files.readString(source("net.openchrom.rcp.compilation.baijiu.ui/src/net/openchrom/rcp/compilation/baijiu/ui/parts/BaijiuMethodPackHomePart.java"));
		assertTrue(methodPart.contains("partService"));
		assertFalse(methodPart.contains("createAnalysisPage(parent, null, \"METHOD\")"));
		String analysisHome = Files.readString(source("net.openchrom.rcp.compilation.baijiu.ui/src/net/openchrom/rcp/compilation/baijiu/ui/parts/BaijiuAnalysisHomePart.java"));
		assertTrue(analysisHome.contains("active != BaijiuPlantNav.Section.CALIBRATE && active != BaijiuPlantNav.Section.QUANT"));
		assertTrue(source.contains("fillingTable"));
		String calibrationPage = source.substring(source.indexOf("private Composite createStandardCalibrationPage"), source.indexOf("private Composite createMultipointTab"));
		assertTrue(calibrationPage.contains("fillingTable"));
		assertTrue(calibrationPage.contains("SWT.FILL, SWT.FILL, true, true") || Files.readString(source("net.openchrom.xxd.processor.supplier.baijiu.ui/src/net/openchrom/xxd/processor/supplier/baijiu/ui/shell/WorkingCurveCanvas.java")).contains("SWT.FILL, SWT.FILL, true, true"));
	}

	private static Path source(String suffix) {

		Path[] candidates = { //
				Path.of("openchrom/plugins", suffix), //
				Path.of("plugins", suffix), //
				Path.of("../plugins", suffix), //
				Path.of("../../plugins", suffix)//
		};
		for(Path candidate : candidates) {
			if(Files.exists(candidate)) {
				return candidate;
			}
		}
		throw new IllegalStateException("missing " + suffix);
	}
}
