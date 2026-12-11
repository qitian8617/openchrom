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

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import net.openchrom.xxd.control.supplier.temperature.ui.sequence.InjectionSequence;
import net.openchrom.xxd.control.supplier.temperature.ui.sequence.InjectionStatus;

public class AcquisitionRunNames_1_Test {

	@Test
	public void sequenceRowNamesTheRun() {

		assertEquals("\u6837\u54c1A", AcquisitionRunNames.stem("\u6837\u54c1A", "ignored"));
		assertEquals("S-01", AcquisitionRunNames.stem("", "S-01"));
		assertEquals(AcquisitionRunNames.DEFAULT_STEM, AcquisitionRunNames.stem("  ", null));
	}

	@Test
	public void methodRunTimeStopsTheRunAndManualStopDoesNot() {

		assertFalse(AcquisitionRunNames.shouldAutoStop(10_000, 19 * 60_000));
		assertTrue(AcquisitionRunNames.shouldAutoStop(19 * 60_000, 19 * 60_000));
		assertFalse(AcquisitionRunNames.shouldAutoStop(90_000, 0));
		assertEquals(19 * 60_000, AcquisitionRunNames.emptyRunLengthMs(19 * 60_000));
		assertEquals(30 * 60_000, AcquisitionRunNames.emptyRunLengthMs(0));
	}

	@Test
	public void manualStopMarksTheRowIncompleteAndKeepsThePath() {

		InjectionSequence sequence = new InjectionSequence();
		sequence.add(net.openchrom.xxd.control.supplier.temperature.ui.sequence.InjectionType.SAMPLE, "S-01", "\u6837\u54c1A", "");
		assertEquals(InjectionStatus.RUNNING, sequence.beginCurrent().getStatus());
		assertEquals(InjectionStatus.ABORTED, sequence.abortCurrent("/tmp/Acquisitions/\u6837\u54c1A.ocb").getStatus());
		assertEquals("/tmp/Acquisitions/\u6837\u54c1A.ocb", sequence.get(0).getChromatogramPath());
		assertEquals("\u672a\u5b8c\u6210", sequence.get(0).getStatus().label(true));
		assertEquals(null, sequence.completeCurrent("/tmp/other.ocb"));
	}

	@Test
	public void journalFlushesAPointWithoutReplacingStoredScans() throws Exception {

		Path dir = Files.createTempDirectory("acq-journal");
		try(AcquisitionRunJournal journal = AcquisitionRunJournal.open(dir, "GC-FID")) {
			journal.append(new AcquisitionPoint(1000, 0.25f));
			String text = Files.readString(journal.file());
			assertTrue(text.contains("1000"));
			assertTrue(text.contains("0.25"));
		}
	}
}
