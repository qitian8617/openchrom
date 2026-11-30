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

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.eclipse.chemclipse.logging.core.Logger;

/**
 * Latest raw ACQ millivolts for the detector current. Samples only update this
 * buffer. {@link #poll()} is what asks the UI to paint, and the readiness monitor
 * calls it once per existing {@code READ_FID_STATUS} cycle. Nothing here reads
 * the detector.
 */
public final class FidLiveCurrent {

	private static final Logger logger = Logger.getLogger(FidLiveCurrent.class);
	private static final FidLiveCurrent INSTANCE = new FidLiveCurrent();

	private final Object lock = new Object();
	private final List<Listener> listeners = new CopyOnWriteArrayList<>();
	private final AtomicBoolean hooked = new AtomicBoolean();
	private float latest;
	private boolean held;
	private boolean pending;

	private FidLiveCurrent() {

	}

	public static FidLiveCurrent getInstance() {

		INSTANCE.ensureHooked();
		return INSTANCE;
	}

	/**
	 * No acquisition manager and no instrument. Tests drive {@link #offer(float)}
	 * and {@link #poll()} directly.
	 */
	static FidLiveCurrent detached() {

		return new FidLiveCurrent();
	}

	public void addListener(Listener listener) {

		if(listener != null) {
			listeners.add(listener);
		}
	}

	public void removeListener(Listener listener) {

		listeners.remove(listener);
	}

	public Float latestMillivolts() {

		synchronized(lock) {
			return held ? Float.valueOf(latest) : null;
		}
	}

	void offer(float millivolts) {

		if(!Float.isFinite(millivolts)) {
			return;
		}
		synchronized(lock) {
			latest = millivolts;
			held = true;
			pending = true;
		}
	}

	void reset() {

		synchronized(lock) {
			latest = 0f;
			held = false;
			pending = false;
		}
	}

	void endRun() {

		reset();
		for(Listener listener : List.copyOf(listeners)) {
			try {
				listener.onRunEnded();
			} catch(RuntimeException ex) {
				logger.warn("FID live current listener failed", ex);
			}
		}
	}

	/**
	 * @return the latest sample since the previous poll, or {@code null} when the
	 *         UI must not refresh. Listeners run only in that same case.
	 */
	public Float poll() {

		Float sample;
		List<Listener> current;
		synchronized(lock) {
			if(!pending) {
				return null;
			}
			pending = false;
			sample = Float.valueOf(latest);
			current = List.copyOf(listeners);
		}
		for(Listener listener : current) {
			try {
				listener.onDisplayedSample(sample.floatValue());
			} catch(RuntimeException ex) {
				logger.warn("FID live current listener failed", ex);
			}
		}
		return sample;
	}

	private void ensureHooked() {

		if(!hooked.compareAndSet(false, true)) {
			return;
		}
		RealtimeAcquisitionManager.getInstance().addListener(new IAcquisitionListener() {

			@Override
			public void onAcquisitionStarted(IChromatogramCSD chromatogram) {

				reset();
			}

			@Override
			public void onSampleAppended(IChromatogramCSD chromatogram, AcquisitionPoint point, int totalPoints) {

				if(point != null) {
					offer(point.signal());
				}
			}

			@Override
			public void onAcquisitionCompleted(IChromatogramCSD chromatogram) {

				endRun();
			}

			@Override
			public void onAcquisitionFailed(String reason, Throwable throwable) {

				endRun();
			}
		});
	}

	@FunctionalInterface
	public interface Listener {

		void onDisplayedSample(float millivolts);

		/**
		 * The run finished or failed and the live sample was cleared. The status
		 * line should show the cached {@code READ_FID_STATUS} current again.
		 */
		default void onRunEnded() {

		}
	}
}
