/*******************************************************************************
 * Copyright (c) 2026 OpenChrom.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package net.openchrom.xxd.processor.supplier.baijiu.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class BaijiuCalibrationGate_1_Test {

	@Test
	public void defaultMethodHasNoCalibration() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		assertFalse(BaijiuCalibrationGate.allowsQuantitation(settings));
		String message = BaijiuCalibrationGate.blockingMessage(settings);
		assertNotNull(message);
		assertMissingCalMessage(message);
	}

	@Test
	public void methanolAloneDoesNotAllowQuantitation() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		assertFalse(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertMissingCalMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void everyQuantifiedComponentWithRfAllowsQuantitation() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		BaijiuQuantFixtures.seedUnitResponseFactors(settings);
		assertTrue(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertNull(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void customMethodDoesNotRequireTheCatalog() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.2d, 0.05d, true);
		settings.addComponent("Skip", 2.0d, 0.05d, false);
		settings.getResponseFactors().put(alpha.getId(), 0.005d);
		assertFalse(settings.containsCatalog());
		assertTrue(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertNull(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void missingQuantifiedComponentBlocksEvenWithoutTheCatalog() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.blank();
		BaijiuCompound alpha = settings.addComponent("Alpha", 1.2d, 0.05d, true);
		BaijiuCompound beta = settings.addComponent("Beta", 2.4d, 0.05d, true);
		settings.getResponseFactors().put(alpha.getId(), 0.005d);
		String message = BaijiuCalibrationGate.blockingMessage(settings);
		assertFalse(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertMissingCalMessage(message);
		assertTrue(message.contains("Beta"), message);
		assertFalse(message.contains(alpha.getId()));
	}

	@Test
	public void nanRfBlocks() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", Double.NaN);
		assertFalse(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertInvalidRfMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void infiniteRfBlocks() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", Double.POSITIVE_INFINITY);
		assertFalse(BaijiuCalibrationGate.isValidResponseFactor(Double.POSITIVE_INFINITY));
		assertInvalidRfMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void zeroRfBlocks() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 0.0d);
		assertFalse(BaijiuCalibrationGate.allowsQuantitation(settings));
		assertInvalidRfMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void outOfBoundsRfBlocks() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0e7d);
		assertFalse(BaijiuCalibrationGate.isValidResponseFactor(1.0e7d));
		assertInvalidRfMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	@Test
	public void invalidRfOnOtherCompoundBlocksEvenIfMethanolValid() {

		BaijiuMethodSettings settings = BaijiuMethodSettings.defaultNongxiangFid();
		settings.getResponseFactors().put("methanol", 1.0d);
		settings.getResponseFactors().put("acetaldehyde", Double.NaN);
		assertInvalidRfMessage(BaijiuCalibrationGate.blockingMessage(settings));
	}

	private static void assertMissingCalMessage(String message) {

		assertNotNull(message);
		assertTrue(message.contains("\u65e0\u6cd5\u5b9a\u91cf"), message);
		assertTrue(message.contains("\u5c1a\u672a\u6821\u6b63"), message);
		assertTrue(message.contains("Cannot quantify"), message);
		assertTrue(message.contains("response factor"), message);
	}

	private static void assertInvalidRfMessage(String message) {

		assertNotNull(message);
		assertTrue(message.contains("\u65e0\u6cd5\u5b9a\u91cf"), message);
		assertTrue(message.contains("RF \u65e0\u6548") || message.contains("\u54cd\u5e94\u56e0\u5b50"), message);
		assertTrue(message.contains("Cannot quantify"), message);
		assertTrue(message.contains("invalid"), message);
	}
}
