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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcAcqPayloadCodec;
import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcAcqSample;

public class AcquisitionChromatogramStore_1_Test {

	@TempDir
	Path tempDir;

	@Test
	public void directoryPropertyOverridesDefault() {

		String previous = System.getProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY);
		try {
			System.setProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY, tempDir.resolve("runs").toString());
			assertEquals(tempDir.resolve("runs"), AcquisitionChromatogramStore.resolveDirectory());
		} finally {
			if(previous == null) {
				System.clearProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY);
			} else {
				System.setProperty(AcquisitionChromatogramStore.DIRECTORY_PROPERTY, previous);
			}
		}
	}

	@Test
	public void emptyChromatogramFailsWithChineseReason() {

		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.createChromatogram();
		AcquisitionSaveResult result = AcquisitionChromatogramStore.save(chromatogram, tempDir);
		assertFalse(result.isSuccess());
		assertEquals(0, result.getPoints());
		assertTrue(result.getReason().contains("没有采集数据"));
	}

	@Test
	public void encodePointsWriteChromatogramAndReread() throws IOException {

		List<GcAcqSample> samples = List.of(new GcAcqSample(0, 2f), new GcAcqSample(100, 20f), new GcAcqSample(200, 15f), new GcAcqSample(350, 4f));
		List<AcquisitionPoint> points = GcAcqPayloadCodec.decodeDataBatch(GcAcqPayloadCodec.encodeDataBatch(1, samples)).samples().stream().map(sample -> new AcquisitionPoint(sample.retentionTimeMs(), sample.signal())).toList();
		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(points);
		assertEquals(4, chromatogram.getNumberOfScans());

		AcquisitionSaveResult result = AcquisitionChromatogramStore.save(chromatogram, tempDir);
		assertTrue(result.isSuccess(), () -> "save failed: " + result.getReason());
		assertNotNull(result.getFile());
		assertTrue(result.getFile().isFile());
		assertTrue(result.getFile().length() > 0L);
		assertEquals(4, result.getPoints());

		if(result.getFormat() == AcquisitionSaveResult.Format.XY || result.getFile().getName().endsWith(ChemclipseXyCsdFiles.EXTENSION)) {
			List<AcquisitionPoint> reread = ChemclipseXyCsdFiles.read(result.getFile().toPath());
			assertEquals(4, reread.size());
			assertEquals(0, reread.get(0).retentionTimeMs());
			assertEquals(FidSignalScale.picoamps(2f), reread.get(0).signal(), Math.abs(FidSignalScale.picoamps(2f)) * 1.0e-4f);
			assertEquals(350, reread.get(3).retentionTimeMs());
		} else {
			assertTrue(result.getFile().getName().endsWith(AcquisitionChromatogramStore.OCB_EXTENSION));
			assertEquals('P', (char)Files.readAllBytes(result.getFile().toPath())[0]);
			assertEquals('K', (char)Files.readAllBytes(result.getFile().toPath())[1]);
		}
	}

	@Test
	public void failedRunCanBePreservedAsEmergencyCopy() throws IOException {

		IChromatogramCSD chromatogram = (IChromatogramCSD)java.lang.reflect.Proxy.newProxyInstance(IChromatogramCSD.class.getClassLoader(), new Class<?>[] {IChromatogramCSD.class}, (proxy, method, args) -> switch(method.getName()) {
			case "getNumberOfScans" -> 2;
			case "getDataName" -> "failed-run";
			case "getScan" -> scanProxy((Integer)args[0] == 1 ? 0 : 100, (Integer)args[0] == 1 ? 2f : 3f);
			default -> throw new UnsupportedOperationException(method.getName());
		});
		java.io.File emergency = AcquisitionChromatogramStore.saveEmergency(chromatogram, tempDir);
		assertNotNull(emergency);
		assertTrue(emergency.getName().endsWith(".acq.tsv"));
		assertEquals(2, ChemclipseXyCsdFiles.read(emergency.toPath()).size());
		assertEquals(3f, ChemclipseXyCsdFiles.read(emergency.toPath()).get(1).signal(), 0.001f);
	}

	private static org.eclipse.chemclipse.csd.model.core.IScanCSD scanProxy(int retentionTime, float signal) {

		return (org.eclipse.chemclipse.csd.model.core.IScanCSD)java.lang.reflect.Proxy.newProxyInstance(org.eclipse.chemclipse.csd.model.core.IScanCSD.class.getClassLoader(), new Class<?>[] {org.eclipse.chemclipse.csd.model.core.IScanCSD.class}, (proxy, method, args) -> switch(method.getName()) {
			case "getRetentionTime" -> retentionTime;
			case "getTotalSignal" -> signal;
			default -> throw new UnsupportedOperationException(method.getName());
		});
	}

	@Test
	public void logMillivoltsAreStoredAsPicoampsForIntegration() {

		assertEquals(-800f, AcquisitionChromatogramStore.normalizeSignal(-800f), 0f);
		assertEquals(0f, AcquisitionChromatogramStore.normalizeSignal(Float.NaN), 0f);
		assertEquals(0f, FidSignalScale.picoamps(Float.NaN), 0f);
		assertEquals(0f, FidSignalScale.picoamps(Float.POSITIVE_INFINITY), 0f);
		assertEquals(0f, FidSignalScale.picoamps(Float.NEGATIVE_INFINITY), 0f);
		assertEquals(10f, FidSignalScale.picoamps(-800f), 0.001f);
		assertEquals(100f, FidSignalScale.picoamps(-600f), 0.001f);
		assertEquals(1000f, FidSignalScale.picoamps(-400f), 0.001f);
		assertEquals(34.45f, FidSignalScale.picoamps(-692.556f), 0.02f);

		IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(List.of( //
				new AcquisitionPoint(0, -800f), //
				new AcquisitionPoint(60_000, -692.556f), //
				new AcquisitionPoint(120_000, -600f), //
				new AcquisitionPoint(180_000, Float.NaN)));
		assertEquals(FidSignalScale.UNIT, chromatogram.getIntensityUnit());
		assertEquals(10f, chromatogram.getScan(1).getTotalSignal(), 0.001f);
		assertEquals(34.45f, chromatogram.getScan(2).getTotalSignal(), 0.02f);
		assertEquals(100f, chromatogram.getScan(3).getTotalSignal(), 0.001f);
		assertEquals(0f, chromatogram.getScan(4).getTotalSignal(), 0f);
		/*
		 * Recommended integration and quantitation read these stored scan
		 * intensities. A trapezoid between the first two points is therefore
		 * picoamp-seconds, not a millivolt area.
		 */
		double picoampSeconds = (chromatogram.getScan(1).getTotalSignal() + chromatogram.getScan(2).getTotalSignal()) / 2.0d * 60.0d;
		assertEquals(10d, chromatogram.getScan(1).getTotalSignal(), 0.001d);
		assertTrue(picoampSeconds > 20d * 60d && picoampSeconds < 40d * 60d, () -> Double.toString(picoampSeconds));
	}

	@Test
	public void sanitizeRemovesPathSeparators() {

		assertEquals("run_a_b", AcquisitionChromatogramStore.sanitizeFileName("run/a\\b"));
	}
}
