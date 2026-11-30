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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import net.openchrom.xxd.control.supplier.temperature.ui.communication.FidReadiness;
import net.openchrom.xxd.control.supplier.temperature.ui.communication.GcTcpConnection;

public class FidLiveCurrent_1_Test {

	private static final String CHINESE_STATUS = "状态: 火焰稳定 · 已着火 · 空气阀开 · 检测器 180.0°C · 电流 6 pA";
	private static final float BASELINE_MV = -800f;
	private static final float PEAK_MV = -619.382f;

	@Test
	public void idleKeepsFrozenCacheWhileLiveSampleIsIgnored() {

		GcTcpConnection.FidStatus frozen = fidStatus(true, 6);
		assertEquals("6", FidCurrentDisplay.text(false, Float.valueOf(BASELINE_MV), frozen));
		assertEquals("6", FidCurrentDisplay.text(true, null, frozen));
		assertEquals(FidReadiness.formatPa(null), FidCurrentDisplay.text(false, Float.valueOf(BASELINE_MV), null));
		assertEquals("—", FidCurrentDisplay.text(false, Float.valueOf(PEAK_MV), fidStatus(false, 6)));
		assertEquals("10", FidCurrentDisplay.text(true, Float.valueOf(BASELINE_MV), frozen));
		assertEquals("80", FidCurrentDisplay.text(true, Float.valueOf(PEAK_MV), frozen));
	}

	@Test
	public void electrometerAnchorsMatchTheSharedPicoampFormula() {

		assertEquals(10f, FidSignalScale.picoamps(BASELINE_MV), 0.01f);
		assertEquals(100f, FidSignalScale.picoamps(-600f), 0.05f);
		assertEquals(80f, FidSignalScale.picoamps(PEAK_MV), 0.5f);
		assertEquals(0f, FidSignalScale.picoamps(Float.NaN), 0f);
		assertEquals(0f, FidSignalScale.picoamps(Float.POSITIVE_INFINITY), 0f);
		assertEquals("10", FidCurrentDisplay.formatSample(BASELINE_MV));
		assertEquals("100", FidCurrentDisplay.formatSample(-600f));
		assertEquals("80", FidCurrentDisplay.formatSample(PEAK_MV));
	}

	@Test
	public void offersDoNotPaintUntilThePollAndThePollShowsTheLatestSample() {

		FidLiveCurrent live = FidLiveCurrent.detached();
		int[] paints = {0};
		float[] shown = {Float.NaN};
		live.addListener(millivolts -> {
			paints[0]++;
			shown[0] = millivolts;
		});
		for(int i = 0; i < 10; i++) {
			live.offer(i == 9 ? PEAK_MV : BASELINE_MV);
			assertEquals(0, paints[0], "acquisition samples must not refresh the detector page");
		}
		assertEquals(Float.valueOf(PEAK_MV), live.poll());
		assertEquals(1, paints[0]);
		assertEquals(PEAK_MV, shown[0], 0f);
		assertEquals("80", FidCurrentDisplay.formatSample(shown[0]));
		assertNull(live.poll(), "a poll with no new sample must not refresh again");
		assertEquals(1, paints[0]);
		live.offer(Float.NaN);
		assertNull(live.poll());
		assertEquals(1, paints[0]);
		live.reset();
		live.offer(BASELINE_MV);
		live.reset();
		assertNull(live.latestMillivolts());
		assertNull(live.poll());
		assertEquals(1, paints[0]);
		int[] ended = {0};
		live.addListener(new FidLiveCurrent.Listener() {

			@Override
			public void onDisplayedSample(float millivolts) {

				if(Float.isNaN(millivolts)) {
					paints[0]++;
				}
			}

			@Override
			public void onRunEnded() {

				ended[0]++;
			}
		});
		live.offer(BASELINE_MV);
		live.endRun();
		assertNull(live.latestMillivolts());
		assertEquals(1, ended[0]);
		assertEquals(1, paints[0]);
	}

	@Test
	public void oneSecondWindowsPaintOnceAndOnlyTheCurrentNumberChanges() {

		FidLiveCurrent live = FidLiveCurrent.detached();
		String[] label = {CHINESE_STATUS + "\n点火未成功，请核对气体。"};
		int[] paints = {0};
		live.addListener(millivolts -> {
			String number = FidCurrentDisplay.formatSample(millivolts);
			String next = FidCurrentDisplay.replaceCurrent(label[0], number, true);
			if(!next.equals(label[0])) {
				paints[0]++;
				label[0] = next;
			}
		});
		float[] windowEnd = {BASELINE_MV, PEAK_MV, -600f};
		String[] expected = {"10", "80", "100"};
		for(int second = 0; second < windowEnd.length; second++) {
			int paintsBefore = paints[0];
			for(int sample = 0; sample < 10; sample++) {
				float millivolts = sample == 9 ? windowEnd[second] : BASELINE_MV;
				live.offer(millivolts);
				assertEquals(paintsBefore, paints[0]);
			}
			assertEquals(Float.valueOf(windowEnd[second]), live.poll());
			assertEquals(paintsBefore + 1, paints[0]);
			assertTrue(label[0].contains("电流 " + expected[second] + " pA"), label[0]);
			assertTrue(label[0].startsWith("状态: 火焰稳定 · 已着火 · 空气阀开 · 检测器 180.0°C · 电流 "), label[0]);
			assertTrue(label[0].endsWith("\n点火未成功，请核对气体。"), label[0]);
			assertFalse(label[0].contains("电流 6 pA"), label[0]);
		}
		assertEquals(3, paints[0], "10 Hz for 3 seconds paints three times, not thirty");
		String english = FidCurrentDisplay.replaceCurrent("Status: Igniting · Flame out · Air valve open · Detector 180.0°C · I 6 pA", "80", false);
		assertEquals("Status: Igniting · Flame out · Air valve open · Detector 180.0°C · I 80 pA", english);
	}

	@Test
	public void detectorPageDoesNotReadOrRelayoutForEachSample() throws Exception {

		String view = source("openchrom/plugins/net.openchrom.xxd.control.supplier.temperature.ui/src/net/openchrom/xxd/control/supplier/temperature/ui/swt/views/DetectorView.java");
		String paint = methodBody(view, "private void paintLiveCurrent");
		assertTrue(paint.contains("replaceCurrent"), paint);
		assertTrue(paint.contains("setText"), paint);
		assertFalse(paint.contains("layout("), paint);
		assertFalse(paint.contains("requestPoll"), paint);
		assertFalse(paint.contains("readFidStatus"), paint);
		assertFalse(view.contains("onSampleAppended"), view);

		String live = source("openchrom/plugins/net.openchrom.xxd.control.supplier.temperature.ui/src/net/openchrom/xxd/control/supplier/temperature/ui/acquisition/FidLiveCurrent.java");
		String appended = methodBody(live, "public void onSampleAppended");
		assertTrue(appended.contains("offer("), appended);
		assertFalse(appended.contains("poll("), appended);
		assertFalse(appended.contains("asyncExec"), appended);

		String monitor = source("openchrom/plugins/net.openchrom.xxd.control.supplier.temperature.ui/src/net/openchrom/xxd/control/supplier/temperature/ui/communication/FidReadinessMonitor.java");
		String pollOnce = methodBody(monitor, "private void pollOnce");
		assertEquals(1, count(pollOnce, "readFidStatus("));
		assertEquals(1, count(pollOnce, "readGasPressure("));
		assertEquals(1, count(pollOnce, "readControlStatus("));
		assertTrue(pollOnce.contains("FidLiveCurrent.getInstance().poll()"), pollOnce);

		String store = source("openchrom/plugins/net.openchrom.xxd.control.supplier.temperature.ui/src/net/openchrom/xxd/control/supplier/temperature/ui/acquisition/AcquisitionChromatogramStore.java");
		assertFalse(store.contains("FidSignalScale"), store);
		String notifier = source("openchrom/plugins/net.openchrom.xxd.control.supplier.temperature.ui/src/net/openchrom/xxd/control/supplier/temperature/ui/acquisition/ChromatogramEditorNotifier.java");
		assertFalse(notifier.contains("FidSignalScale"), notifier);
	}

	private static GcTcpConnection.FidStatus fidStatus(boolean online, int currentPa) {

		return new GcTcpConnection.FidStatus(online, false, false, online, false, true, true, 0, currentPa, 180.0f, online, online ? "flame" : "idle");
	}

	private static String source(String relative) throws Exception {

		Path path = locate("openchrom/" + relative, relative);
		assertTrue(path != null, relative);
		return Files.readString(path, StandardCharsets.UTF_8);
	}

	private static String methodBody(String source, String signature) {

		int start = source.indexOf(signature);
		assertTrue(start > 0, signature);
		int next = source.indexOf("\n\tprivate ", start + signature.length());
		int nextPublic = source.indexOf("\n\tpublic ", start + signature.length());
		int end = source.length();
		if(next > start) {
			end = Math.min(end, next);
		}
		if(nextPublic > start) {
			end = Math.min(end, nextPublic);
		}
		return source.substring(start, end);
	}

	private static int count(String text, String token) {

		int found = 0;
		int from = 0;
		while(from < text.length()) {
			int at = text.indexOf(token, from);
			if(at < 0) {
				return found;
			}
			found++;
			from = at + token.length();
		}
		return found;
	}

	private static Path locate(String... relative) {

		Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
		for(int i = 0; i < 10 && dir != null; i++) {
			for(String rel : relative) {
				Path candidate = dir.resolve(rel);
				if(Files.isRegularFile(candidate)) {
					return candidate.normalize();
				}
			}
			dir = dir.getParent();
		}
		return null;
	}
}
