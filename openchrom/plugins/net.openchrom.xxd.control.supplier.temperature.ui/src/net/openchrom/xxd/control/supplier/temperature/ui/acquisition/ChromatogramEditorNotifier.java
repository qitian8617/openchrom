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

import java.io.File;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.osgi.service.prefs.BackingStoreException;
import org.osgi.service.prefs.Preferences;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.eclipse.chemclipse.csd.model.core.IScanCSD;
import org.eclipse.chemclipse.csd.model.core.selection.IChromatogramSelectionCSD;
import org.eclipse.chemclipse.model.core.IChromatogram;
import org.eclipse.chemclipse.model.selection.IChromatogramSelection;
import org.eclipse.chemclipse.support.ui.activator.ContextAddon;
import org.eclipse.chemclipse.ux.extension.ui.editors.IChromatogramEditor;
import org.eclipse.chemclipse.ux.extension.xxd.ui.editors.ChromatogramEditorCSD;
import org.eclipse.chemclipse.ux.extension.xxd.ui.swt.editors.ExtendedChromatogramUI;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swtchart.extensions.core.IChartSettings;
import org.eclipse.swtchart.extensions.core.IExtendedChart;
import org.eclipse.swtchart.extensions.core.ISecondaryAxisSettings;
import org.eclipse.swtchart.extensions.core.ScrollableChart;

public final class ChromatogramEditorNotifier {

	/**
	 * ChemClipse's default chromatogram series is red ({@code 255,0,0}) and
	 * area-filled down to 0. A flat baseline then paints a red block. The
	 * axis only brackets the stored signals; it does not scale them.
	 */
	static final String CHROMATOGRAM_SERIES_ID = "Chromatogram";
	/**
	 * {@code true} when the operator chose area fill for this editor.
	 * Absent means the plant default: a line.
	 */
	public static final String TRACE_AREA_KEY = "net.openchrom.gcws.traceArea";
	private static final String PLANT_NODE = "net.openchrom.rcp.compilation.baijiu.ui";
	private static final String PLANT_TRACE_KEY = "chromatogramTraceArea";
	private static final String CHEMCLIPSE_NODE = "org.eclipse.chemclipse.ux.extension.xxd.ui";
	private static final String CHEMCLIPSE_AREA_KEY = "enableChromatogramArea";
	private static final String DISPLAY_CHROMATOGRAM_KEY = "net.openchrom.gcws.displayChromatogram";
	private static final String DISPLAY_AXIS_KEY = "net.openchrom.gcws.displayAxis";
	private static final String RANGE_REAPPLY_KEY = "net.openchrom.gcws.rangeReapply";
	private static final String LAYOUT_GUARD_KEY = "net.openchrom.gcws.axisLayout";
	private static final String LAST_REDRAW_KEY = "net.openchrom.gcws.lastRedrawNanos";
	private static final AtomicBoolean LIVE_UPDATE_QUEUED = new AtomicBoolean();

	private ChromatogramEditorNotifier() {
	}

	public static void publishLiveUpdate(IChromatogramCSD chromatogram, IChromatogramSelectionCSD selection) {

		if(chromatogram == null) {
			return;
		}
		synchronized(chromatogram) {
			if(chromatogram.getNumberOfScans() < 2) {
				return;
			}
		}
		if(!RealtimeAcquisitionManager.getInstance().isReceiving()) {
			publishFinalUpdate(chromatogram);
			return;
		}
		IChromatogramSelectionCSD activeSelection = selection;
		if(activeSelection == null) {
			activeSelection = findEditorSelection(chromatogram);
		}
		if(activeSelection == null) {
			return;
		}
		updateEditor(findOpenedPart(chromatogram), activeSelection, false);
	}

	public static void publishFinalUpdate(IChromatogramCSD chromatogram) {

		if(chromatogram == null) {
			return;
		}
		org.eclipse.swt.widgets.Display display = org.eclipse.swt.widgets.Display.getDefault();
		if(display != null && !display.isDisposed() && display.getThread() != Thread.currentThread()) {
			display.asyncExec(() -> publishFinalUpdate(chromatogram));
			return;
		}
		IChromatogramSelectionCSD selection = findEditorSelection(chromatogram);
		if(selection != null) {
			updateEditor(findOpenedPart(chromatogram), selection, true);
		}
	}

	public static void applyDisplayRange(MPart part) {

		if(part == null) {
			return;
		}
		org.eclipse.swt.widgets.Display display = org.eclipse.swt.widgets.Display.getDefault();
		if(!display.isDisposed() && display.getThread() != Thread.currentThread()) {
			display.asyncExec(() -> applyDisplayRange(part));
			return;
		}
		bindEditorViewport(part);
	}

	/**
	 * Selection owned by the editor that is currently showing this chromatogram.
	 * A selection captured when the editor first opened is not reused after the
	 * part is replaced.
	 */
	public static IChromatogramSelectionCSD selectionForOpenEditor(IChromatogramCSD chromatogram) {

		MPart part = findOpenedPart(chromatogram);
		IChromatogramSelectionCSD fromPart = matchSelection(extractCsdSelection(part), chromatogram);
		if(fromPart != null) {
			return fromPart;
		}
		return findEditorSelection(chromatogram);
	}

	static IChromatogramSelection visibleSelection(IChromatogramSelection editorSelection, IChromatogramSelection cached, IChromatogram chromatogram) {

		return LiveTraceSelection.visible(editorSelection, cached, chromatogram);
	}

	public static IChromatogramSelectionCSD findEditorSelection(IChromatogramCSD chromatogram) {

		if(chromatogram == null) {
			return null;
		}
		for(MPart part : collectCandidateParts()) {
			IChromatogramSelectionCSD selection = extractSelection(part, chromatogram);
			if(selection != null) {
				return selection;
			}
		}
		return null;
	}

	public static MPart findOpenedPart(IChromatogramCSD chromatogram) {

		if(chromatogram == null) {
			return null;
		}
		File file = chromatogram.getFile();
		String liveLabel = liveEditorLabel(chromatogram);
		for(MPart part : collectCandidateParts()) {
			if(part.getObject() == chromatogram || extractSelection(part, chromatogram) != null) {
				return part;
			}
			IChromatogramCSD extracted = extractChromatogram(part);
			if(extracted == chromatogram) {
				return part;
			}
			if(file != null && extracted != null && fileEquals(file, extracted.getFile())) {
				return part;
			}
			if(liveLabel != null && liveLabel.equals(part.getLabel())) {
				return part;
			}
		}
		return null;
	}

	private static String liveEditorLabel(IChromatogramCSD chromatogram) {

		String name = chromatogram.getDataName();
		if(name == null || name.isBlank()) {
			name = chromatogram.getName();
		}
		if(name == null || name.isBlank()) {
			return null;
		}
		return name + " [CSD]";
	}

	private static boolean fileEquals(File a, File b) {

		if(a == null || b == null) {
			return false;
		}
		return a.getAbsoluteFile().equals(b.getAbsoluteFile());
	}

	private static IChromatogramCSD extractChromatogram(MPart part) {

		IChromatogramSelectionCSD selection = extractCsdSelection(part);
		if(selection != null && selection.getChromatogram() instanceof IChromatogramCSD chromatogram) {
			return chromatogram;
		}
		Object object = part == null ? null : part.getObject();
		if(object instanceof IChromatogramCSD chromatogram) {
			return chromatogram;
		}
		IEclipseContext context = part == null ? null : part.getContext();
		if(context != null) {
			try {
				IChromatogramCSD fromContext = context.get(IChromatogramCSD.class);
				if(fromContext != null) {
					return fromContext;
				}
			} catch(RuntimeException | LinkageError e) {
				return null;
			}
		}
		return null;
	}

	private static Set<MPart> collectCandidateParts() {

		Set<MPart> parts = new LinkedHashSet<>();
		EPartService partService = ContextAddon.getWindowPartService();
		if(partService != null) {
			Collection<MPart> activeParts = partService.getParts();
			if(activeParts != null) {
				parts.addAll(activeParts);
			}
		}
		EModelService modelService = ContextAddon.getModelService();
		MApplication application = ContextAddon.getApplication();
		if(modelService != null && application != null) {
			List<MPart> editorParts = modelService.findElements(application, null, MPart.class);
			if(editorParts != null) {
				for(MPart part : editorParts) {
					if(ChromatogramEditorCSD.ID.equals(part.getElementId())) {
						parts.add(part);
					}
				}
			}
		}
		return parts;
	}

	private static IChromatogramSelectionCSD extractCsdSelection(MPart part) {

		if(part == null) {
			return null;
		}
		Object object = part.getObject();
		if(object instanceof IChromatogramEditor editor && editor.getChromatogramSelection() instanceof IChromatogramSelectionCSD selection) {
			return selection;
		}
		IEclipseContext context = part.getContext();
		if(context != null) {
			IChromatogramEditor editor = context.get(IChromatogramEditor.class);
			if(editor == null) {
				Object controller = context.get(ChromatogramEditorCSD.class);
				if(controller instanceof IChromatogramEditor chromatogramEditor) {
					editor = chromatogramEditor;
				}
			}
			if(editor != null && editor.getChromatogramSelection() instanceof IChromatogramSelectionCSD selection) {
				return selection;
			}
		}
		try {
			return extractCsdSelectionFromWidget(part.getWidget());
		} catch(RuntimeException | LinkageError e) {
			return null;
		}
	}

	private static IChromatogramSelectionCSD extractCsdSelectionFromWidget(Object widget) {

		if(widget instanceof ExtendedChromatogramUI editor && !editor.isDisposed() && editor.getChromatogramSelection() instanceof IChromatogramSelectionCSD selection) {
			return selection;
		}
		if(widget instanceof Composite composite && !composite.isDisposed()) {
			for(Control child : composite.getChildren()) {
				IChromatogramSelectionCSD selection = extractCsdSelectionFromWidget(child);
				if(selection != null) {
					return selection;
				}
			}
		}
		return null;
	}

	static void bindEditorViewport(MPart part) {

		ExtendedChromatogramUI editor = part == null ? null : findExtendedEditor(part.getWidget());
		if(editor == null || editor.isDisposed()) {
			return;
		}
		Runnable bind = () -> {
			if(editor.isDisposed()) {
				return;
			}
			IChromatogramSelection selection = extractCsdSelection(part);
			if(selection == null || selection.getChromatogram() == null) {
				return;
			}
			IChromatogram chromatogram = selection.getChromatogram();
			Viewport viewport = readViewport(editor);
			if(viewport == null) {
				editor.setData(DISPLAY_AXIS_KEY, refreshSelectionRange(selection, chromatogram, null));
				editor.update();
				applyChartRange(editor, selection);
				viewport = readViewport(editor);
			}
			DisplayState previous = displayState(editor);
			boolean same = previous != null && previous.chromatogram() == chromatogram;
			DataSignature rendered = same ? previous.dataSignature() : readDataSignature(chromatogram);
			boolean followLive = same && previous.followLive();
			editor.setData(DISPLAY_CHROMATOGRAM_KEY, new DisplayState(chromatogram, rendered, viewport, followLive));
		};
		runOnDisplay(editor, bind);
	}

	static void updateEditor(MPart part, IChromatogramSelection selection, boolean preserveViewport) {

		if(part == null) {
			return;
		}
		ExtendedChromatogramUI editor = findExtendedEditor(part.getWidget());
		if(editor == null || editor.isDisposed()) {
			return;
		}
		Runnable update = () -> {
			if(editor.isDisposed()) {
				return;
			}
			IChromatogram hinted = selection != null ? selection.getChromatogram() : null;
			if(hinted == null && editor.getChromatogramSelection() != null) {
				hinted = editor.getChromatogramSelection().getChromatogram();
			}
			IChromatogramSelection current = visibleSelection(editor.getChromatogramSelection(), selection, hinted);
			if(current == null || current.getChromatogram() == null) {
				return;
			}
			IChromatogram chromatogram = current.getChromatogram();
			DisplayState previous = displayState(editor);
			boolean same = previous != null && previous.chromatogram() == chromatogram;
			Viewport actual = readViewport(editor);
			DataSignature latest = readDataSignature(chromatogram);
			boolean followLive = !preserveViewport;
			int dataStop;
			synchronized(chromatogram) {
				dataStop = chromatogram.getStopRetentionTime();
			}
			if(same && actual != null && latest.equals(previous.dataSignature()) && seriesReachesStop(editor, chromatogram)) {
				/*
				 * No new scan. If the chart has fitted itself to the series,
				 * put the stable window back. Do not remember that fit.
				 */
				if(followLive && AcquisitionDisplayRange.isSeriesExtent(actual.xMin(), actual.xMax(), dataStop)) {
					applyChartRange(editor, current);
				}
				editor.setData(DISPLAY_CHROMATOGRAM_KEY, new DisplayState(chromatogram, previous.dataSignature(), previous.viewport(), followLive));
				return;
			}
			if(followLive && !redrawDue(editor, latest.scans())) {
				return;
			}
			boolean minutesViewport = dataStop > 10_000 && actual != null && actual.xMax() > 0d && actual.xMax() < dataStop / 20d;
			boolean seriesExtent = actual != null && AcquisitionDisplayRange.isSeriesExtent(actual.xMin(), actual.xMax(), dataStop);
			boolean keepOperatorX = followLive && !minutesViewport && !seriesExtent && same && previous != null && actual != null && AcquisitionDisplayRange.operatorAdjustedX(actual.xMin(), actual.xMax(), new AcquisitionDisplayRange.Axis((int)Math.round(previous.viewport().xMin()), (int)Math.round(previous.viewport().xMax()), (float)previous.viewport().yMin(), (float)previous.viewport().yMax()));
			if(keepOperatorX) {
				int dataStart;
				synchronized(chromatogram) {
					dataStart = chromatogram.getStartRetentionTime();
				}
				current.setRanges(dataStart, dataStop, (float)actual.yMin(), (float)actual.yMax(), false);
				editor.setData(DISPLAY_AXIS_KEY, new AcquisitionDisplayRange.Axis((int)Math.round(actual.xMin()), (int)Math.round(actual.xMax()), (float)actual.yMin(), (float)actual.yMax()));
			} else {
				editor.setData(DISPLAY_AXIS_KEY, refreshSelectionRange(current, chromatogram, same ? previous : null));
			}
			setEditorUpdatesSuspended(editor, false);
			editor.update();
			decimateDisplaySeries(editor);
			applyTraceStyle(editor);
			applyChartRange(editor, current);
			if(followLive) {
				setEditorUpdatesSuspended(editor, true);
			}
			layoutChartAxes(editor);
			reapplyDisplayRangeLater(editor, current);
			editor.setData(LAST_REDRAW_KEY, Long.valueOf(System.nanoTime()));
			/*
			 * Remember the window we applied. The selection span is only
			 * which scans were copied; storing that instead makes the next
			 * pass treat the chart's fit-to-data as an operator zoom.
			 */
			AcquisitionDisplayRange.Axis applied = editor.getData(DISPLAY_AXIS_KEY) instanceof AcquisitionDisplayRange.Axis stored ? stored : null;
			Viewport renderedViewport = applied == null ? readViewport(editor) : new Viewport(applied.xStart(), applied.xStop(), applied.yMin(), applied.yMax());
			if(renderedViewport == null) {
				renderedViewport = readViewport(editor);
			}
			if(renderedViewport == null) {
				return;
			}
			editor.setData(DISPLAY_CHROMATOGRAM_KEY, new DisplayState(chromatogram, latest, renderedViewport, followLive));
		};
		runOnDisplay(editor, update);
	}

	private static void setEditorUpdatesSuspended(ExtendedChromatogramUI editor, boolean suspended) {

		try {
			java.lang.reflect.Field field = editor.getClass().getDeclaredField("suspendUpdate");
			field.setAccessible(true);
			field.setBoolean(editor, suspended);
		} catch(ReflectiveOperationException e) {
			// the range is reapplied after refresh either way
		}
	}

	private static boolean redrawDue(ExtendedChromatogramUI editor, int scans) {

		Object stamp = editor.getData(LAST_REDRAW_KEY);
		long last = stamp instanceof Long value ? value.longValue() : 0L;
		return AcquisitionDisplayCadence.due(last, System.nanoTime(), scans);
	}

	private static void runOnDisplay(ExtendedChromatogramUI editor, Runnable runnable) {

		org.eclipse.swt.widgets.Display display = editor.getDisplay();
		if(display.getThread() == Thread.currentThread()) {
			runnable.run();
			return;
		}
		if(!LIVE_UPDATE_QUEUED.compareAndSet(false, true)) {
			return;
		}
		display.asyncExec(() -> {
			LIVE_UPDATE_QUEUED.set(false);
			if(!editor.isDisposed()) {
				runnable.run();
			}
		});
	}

	private static DisplayState displayState(ExtendedChromatogramUI editor) {

		return editor.getData(DISPLAY_CHROMATOGRAM_KEY) instanceof DisplayState state ? state : null;
	}

	private static DataSignature readDataSignature(IChromatogram chromatogram) {

		synchronized(chromatogram) {
			return new DataSignature(chromatogram.getNumberOfScans(), chromatogram.getPeaks().size(), System.identityHashCode(chromatogram.getBaselineModel()));
		}
	}

	private static Viewport readViewport(ExtendedChromatogramUI editor) {

		if(editor.getChromatogramChart() == null) {
			return null;
		}
		org.eclipse.swtchart.IAxis xAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getXAxis(0);
		org.eclipse.swtchart.IAxis yAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getYAxis(0);
		if(xAxis == null || yAxis == null) {
			return null;
		}
		org.eclipse.swtchart.Range x = xAxis.getRange();
		org.eclipse.swtchart.Range y = yAxis.getRange();
		if(x == null || y == null || !Double.isFinite(x.lower) || !Double.isFinite(x.upper) || !Double.isFinite(y.lower) || !Double.isFinite(y.upper) || x.upper <= x.lower || y.upper <= y.lower) {
			return null;
		}
		return new Viewport(x.lower, x.upper, y.lower, y.upper);
	}

	private record DisplayState(IChromatogram chromatogram, DataSignature dataSignature, Viewport viewport, boolean followLive) {
	}

	private record DataSignature(int scans, int peaks, int baselineIdentity) {
	}

	private record Viewport(double xMin, double xMax, double yMin, double yMax) {
	}

	private static void applyChartRange(ExtendedChromatogramUI editor, IChromatogramSelection selection) {

		if(selection == null) {
			return;
		}
		IExtendedChart chart = editor.getChromatogramChart();
		if(chart == null) {
			return;
		}
		org.eclipse.swtchart.IAxis xAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getXAxis(0);
		org.eclipse.swtchart.IAxis yAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getYAxis(0);
		boolean changed = false;
		hideRelativeIntensityAxis(chart);
		AcquisitionDisplayRange.Axis display = editor.getData(DISPLAY_AXIS_KEY) instanceof AcquisitionDisplayRange.Axis stored ? stored : displayAxis(selection);
		/*
		 * chart.setRange pulls the upper end back to the last scan, so a
		 * one-minute window never sticks. The axis itself keeps the range.
		 */
		if(xAxis != null && display != null) {
			org.eclipse.swtchart.Range desired = new org.eclipse.swtchart.Range(display.xStart(), display.xStop());
			org.eclipse.swtchart.Range range = xAxis.getRange();
			if(range == null || range.lower != desired.lower || range.upper != desired.upper) {
				xAxis.setRange(new org.eclipse.swtchart.Range(display.xStart(), display.xStop()));
				changed = true;
			}
		}
		if(yAxis != null && display != null) {
			org.eclipse.swtchart.Range desired = new org.eclipse.swtchart.Range(display.yMin(), display.yMax());
			org.eclipse.swtchart.Range range = yAxis.getRange();
			if(range == null || range.lower != desired.lower || range.upper != desired.upper) {
				yAxis.setRange(new org.eclipse.swtchart.Range(display.yMin(), display.yMax()));
				changed = true;
			}
			/*
			 * The plot already has a border. The axis line is drawn to the
			 * full control height and sticks out above that border.
			 */
			yAxis.setDrawAxisLine(false);
			labelSignalAxis(yAxis);
		}
		layoutChartAxes(editor);
		if(changed) {
			editor.getChromatogramChart().redraw();
		}
	}

	/**
	 * The editor refresh fits the axes to the copied scans. Run once more
	 * after that refresh returns so the stable window is what stays on screen.
	 */
	private static void reapplyDisplayRangeLater(ExtendedChromatogramUI editor, IChromatogramSelection selection) {

		if(Boolean.TRUE.equals(editor.getData(RANGE_REAPPLY_KEY))) {
			return;
		}
		editor.setData(RANGE_REAPPLY_KEY, Boolean.TRUE);
		org.eclipse.swt.widgets.Display display = editor.getDisplay();
		if(display == null || display.isDisposed()) {
			editor.setData(RANGE_REAPPLY_KEY, Boolean.FALSE);
			return;
		}
		display.asyncExec(() -> {
			if(editor.isDisposed()) {
				return;
			}
			try {
				applyChartRange(editor, selection);
			} finally {
				editor.setData(RANGE_REAPPLY_KEY, Boolean.FALSE);
			}
		});
	}

	/**
	 * Resize the axis controls to the plot after a range change. Without
	 * this, the left intensity line keeps the previous height and draws
	 * above the plot when the scale grows.
	 */
	private static void layoutChartAxes(ExtendedChromatogramUI editor) {

		if(Boolean.TRUE.equals(editor.getData(LAYOUT_GUARD_KEY))) {
			return;
		}
		editor.setData(LAYOUT_GUARD_KEY, Boolean.TRUE);
		try {
			if(editor.getChromatogramChart() == null) {
				return;
			}
			org.eclipse.swtchart.Chart base = editor.getChromatogramChart().getBaseChart();
			if(base == null || base.isDisposed()) {
				return;
			}
			base.updateLayout();
			base.redraw();
		} catch(RuntimeException e) {
			// the range is already set; a later paint still uses it
		} finally {
			editor.setData(LAYOUT_GUARD_KEY, Boolean.FALSE);
		}
	}

	/**
	 * ChemClipse draws a second Y axis, Intensity [%]. The plant chart is one
	 * signed pA axis, while acquiring and after the run is saved.
	 * <p>
	 * {@code getChartSettings} and {@code applySettings} are on
	 * {@link ScrollableChart}. {@link IExtendedChart} only exposes
	 * {@code setRange}.
	 */
	private static void hideRelativeIntensityAxis(IExtendedChart chart) {

		if(!(chart instanceof ScrollableChart scrollable)) {
			return;
		}
		try {
			IChartSettings settings = scrollable.getChartSettings();
			if(settings == null || settings.getSecondaryAxisSettingsListY() == null) {
				return;
			}
			boolean changed = false;
			for(ISecondaryAxisSettings axis : settings.getSecondaryAxisSettingsListY()) {
				if(axis != null && (axis.isVisible() || axis.isTitleVisible())) {
					axis.setVisible(false);
					axis.setTitleVisible(false);
					changed = true;
				}
			}
			if(changed) {
				scrollable.applySettings(settings);
			}
		} catch(RuntimeException e) {
			// the primary pA axis is still labeled below
		}
	}

	private static AcquisitionDisplayRange.Axis displayAxis(IChromatogramSelection selection) {

		if(selection == null || selection.getChromatogram() == null) {
			return null;
		}
		IChromatogram chromatogram = selection.getChromatogram();
		int start;
		int stop;
		float min;
		float max;
		synchronized(chromatogram) {
			start = chromatogram.getStartRetentionTime();
			stop = chromatogram.getStopRetentionTime();
			min = chromatogram.getMinSignal();
			max = chromatogram.getMaxSignal();
		}
		boolean liveRun = RealtimeAcquisitionManager.getInstance().isReceiving() && RealtimeAcquisitionManager.getInstance().getChromatogram() == chromatogram;
		int planned = liveRun ? AcquisitionDisplayPlan.activeStopMs() : 0;
		return AcquisitionDisplayRange.live(start, stop, min, max, planned, null);
	}

	private static void labelSignalAxis(org.eclipse.swtchart.IAxis yAxis) {

		try {
			org.eclipse.swtchart.ITitle title = yAxis.getTitle();
			if(title == null) {
				return;
			}
			if(!ChromatogramSignalDisplay.AXIS_TITLE.equals(title.getText())) {
				title.setText(ChromatogramSignalDisplay.AXIS_TITLE);
			}
			title.setVisible(true);
		} catch(RuntimeException e) {
			// chart still draws the series
		}
	}

	/**
	 * ChemClipse's chart preference defaults to a filled area. The plant
	 * default is a line until the operator uses the chart toggle. A later
	 * {@code editor.update()} rebuilds the series from that preference, so
	 * the choice is stored there as well as on the editor.
	 */
	public static void installLineDefault() {

		Preferences plant = InstanceScope.INSTANCE.getNode(PLANT_NODE);
		String chosen = plant.get(PLANT_TRACE_KEY, null);
		if(chosen == null) {
			rememberTraceArea(false);
			return;
		}
		setChemclipseArea("area".equals(chosen));
	}

	/**
	 * Flip line and area for the open editor. The chart toolbar calls this.
	 *
	 * @return the area-fill state after the click
	 */
	public static boolean toggleTraceArea(Object editor) {

		boolean area = !traceAreaChosen(editor);
		if(editor instanceof org.eclipse.swt.widgets.Widget widget && !widget.isDisposed()) {
			widget.setData(TRACE_AREA_KEY, Boolean.valueOf(area));
		}
		rememberTraceArea(area);
		applyTraceStyle(editor);
		return area;
	}

	public static boolean traceAreaSelected(Object editor) {

		return traceAreaChosen(editor);
	}

	/**
	 * Paint the chromatogram series as a line, or as an area when the
	 * operator has chosen that. Peak and baseline series are left alone.
	 */
	public static void applyTraceStyle(Object editor) {

		if(!(editor instanceof ExtendedChromatogramUI chart) || chart.isDisposed() || chart.getChromatogramChart() == null) {
			return;
		}
		org.eclipse.swtchart.ISeries<?> series = chart.getChromatogramChart().getBaseChart().getSeriesSet().getSeries(CHROMATOGRAM_SERIES_ID);
		if(series instanceof org.eclipse.swtchart.ILineSeries<?> line) {
			line.enableArea(traceAreaChosen(editor));
			line.setLineWidth(1);
			chart.getChromatogramChart().redraw();
		}
	}

	private static boolean traceAreaChosen(Object editor) {

		if(editor instanceof org.eclipse.swt.widgets.Widget widget && !widget.isDisposed() && widget.getData(TRACE_AREA_KEY) instanceof Boolean chosen) {
			return chosen.booleanValue();
		}
		return "area".equals(InstanceScope.INSTANCE.getNode(PLANT_NODE).get(PLANT_TRACE_KEY, "line"));
	}

	private static void rememberTraceArea(boolean area) {

		Preferences plant = InstanceScope.INSTANCE.getNode(PLANT_NODE);
		plant.put(PLANT_TRACE_KEY, area ? "area" : "line");
		try {
			plant.flush();
		} catch(BackingStoreException e) {
			// the editor flag still holds the choice for this session
		}
		setChemclipseArea(area);
	}

	private static void setChemclipseArea(boolean area) {

		try {
			org.osgi.framework.Bundle bundle = org.eclipse.core.runtime.Platform.getBundle(CHEMCLIPSE_NODE);
			if(bundle == null) {
				return;
			}
			Class<?> supplier = bundle.loadClass("org.eclipse.chemclipse.ux.extension.xxd.ui.preferences.PreferenceSupplier");
			Object store = supplier.getMethod("getPreferenceStore").invoke(null);
			store.getClass().getMethod("setValue", String.class, boolean.class).invoke(store, CHEMCLIPSE_AREA_KEY, Boolean.valueOf(area));
		} catch(ReflectiveOperationException | RuntimeException e) {
			Preferences node = InstanceScope.INSTANCE.getNode(CHEMCLIPSE_NODE);
			node.putBoolean(CHEMCLIPSE_AREA_KEY, area);
			try {
				node.flush();
			} catch(BackingStoreException ignored) {
				// the editor flag still holds the choice for this session
			}
		}
	}

	private static boolean seriesReachesStop(ExtendedChromatogramUI editor, IChromatogram chromatogram) {

		if(editor == null || editor.isDisposed() || editor.getChromatogramChart() == null || chromatogram == null) {
			return false;
		}
		org.eclipse.swtchart.ISeries<?> series = editor.getChromatogramChart().getBaseChart().getSeriesSet().getSeries(CHROMATOGRAM_SERIES_ID);
		if(series == null || series.getXSeries() == null || series.getXSeries().length == 0) {
			return false;
		}
		double[] xs = series.getXSeries();
		double maxX = xs[xs.length - 1];
		if(xs[0] > maxX) {
			maxX = xs[0];
		}
		int stop;
		synchronized(chromatogram) {
			stop = chromatogram.getStopRetentionTime();
		}
		if(maxX + 1d >= stop) {
			return true;
		}
		/*
		 * Some charts plot minutes while the model stores milliseconds.
		 * Either scale counts as caught up. A stale series still fails both.
		 */
		return Math.abs(maxX * 60000d - stop) <= 1d || (stop > 60000 && Math.abs(maxX - stop / 60000d) <= 0.002d);
	}

	private static ExtendedChromatogramUI findExtendedEditor(Object widget) {

		if(widget instanceof ExtendedChromatogramUI editor) {
			return editor;
		}
		if(widget instanceof Composite composite && !composite.isDisposed()) {
			for(Control child : composite.getChildren()) {
				ExtendedChromatogramUI editor = findExtendedEditor(child);
				if(editor != null) {
					return editor;
				}
			}
		}
		return null;
	}

	private static IChromatogramSelectionCSD extractSelection(MPart part, IChromatogramCSD chromatogram) {

		return matchSelection(extractCsdSelection(part), chromatogram);
	}

	private static IChromatogramSelectionCSD matchSelection(IChromatogramSelection selection, IChromatogramCSD chromatogram) {

		if(selection instanceof IChromatogramSelectionCSD chromatogramSelectionCSD && selection.getChromatogram() == chromatogram) {
			return chromatogramSelectionCSD;
		}
		return null;
	}

	private static void decimateDisplaySeries(ExtendedChromatogramUI editor) {

		if(editor.getChromatogramChart() == null) {
			return;
		}
		org.eclipse.swtchart.ISeries<?> series = editor.getChromatogramChart().getBaseChart().getSeriesSet().getSeries(CHROMATOGRAM_SERIES_ID);
		if(series == null) {
			return;
		}
		double[] y = asDoubles(series.getYSeries());
		double[][] reduced = AcquisitionDisplayCadence.decimate(series.getXSeries(), y, AcquisitionDisplayCadence.MAX_DISPLAY_POINTS);
		if(reduced == null) {
			return;
		}
		replaceSeries(series, reduced[0], reduced[1]);
	}

	private static double[] asDoubles(Object raw) {

		if(raw instanceof double[] values) {
			return values;
		}
		if(raw instanceof Double[] boxed) {
			double[] values = new double[boxed.length];
			for(int i = 0; i < boxed.length; i++) {
				values[i] = boxed[i] == null ? 0d : boxed[i].doubleValue();
			}
			return values;
		}
		return null;
	}

	/**
	 * SWTChart 1.x types the Y series. Try the primitive setter, then the
	 * boxed one. A miss leaves the full series; stored scans are untouched.
	 */
	private static void replaceSeries(org.eclipse.swtchart.ISeries<?> series, double[] x, double[] y) {

		try {
			series.getClass().getMethod("setXSeries", double[].class).invoke(series, x);
		} catch(ReflectiveOperationException e) {
			return;
		}
		try {
			series.getClass().getMethod("setYSeries", double[].class).invoke(series, y);
			return;
		} catch(NoSuchMethodException e) {
			Double[] boxed = new Double[y.length];
			for(int i = 0; i < y.length; i++) {
				boxed[i] = Double.valueOf(y[i]);
			}
			try {
				try {
					series.getClass().getMethod("setYSeries", Double[].class).invoke(series, (Object)boxed);
				} catch(NoSuchMethodException missing) {
					series.getClass().getMethod("setYSeries", Object[].class).invoke(series, (Object)boxed);
				}
			} catch(ReflectiveOperationException ignored) {
				// full series stays on screen
			}
		} catch(ReflectiveOperationException e) {
			// full series stays on screen
		}
	}

	private static AcquisitionDisplayRange.Axis refreshSelectionRange(IChromatogramSelection selection, IChromatogram chromatogram, DisplayState previous) {

		int startRetentionTime;
		int stopRetentionTime;
		float minSignal;
		float maxSignal;
		IScanCSD latestScan = null;
		synchronized(chromatogram) {
			int scans = chromatogram.getNumberOfScans();
			if(scans < 1) {
				return null;
			}
			startRetentionTime = chromatogram.getStartRetentionTime();
			stopRetentionTime = chromatogram.getStopRetentionTime();
			minSignal = chromatogram.getMinSignal();
			maxSignal = chromatogram.getMaxSignal();
			if(selection instanceof IChromatogramSelectionCSD && chromatogram instanceof IChromatogramCSD chromatogramCSD) {
				latestScan = chromatogramCSD.getScan(scans);
			}
		}
		boolean liveRun = RealtimeAcquisitionManager.getInstance().isReceiving() && RealtimeAcquisitionManager.getInstance().getChromatogram() == chromatogram;
		AcquisitionDisplayRange.Axis prior = previous == null || previous.viewport() == null ? null : new AcquisitionDisplayRange.Axis((int)Math.round(previous.viewport().xMin()), (int)Math.round(previous.viewport().xMax()), (float)previous.viewport().yMin(), (float)previous.viewport().yMax());
		if(prior != null && stopRetentionTime > 10_000 && prior.xStop() > 0 && prior.xStop() < stopRetentionTime / 20) {
			prior = null;
		}
		int planned = liveRun ? AcquisitionDisplayPlan.activeStopMs() : 0;
		AcquisitionDisplayRange.Axis axis = AcquisitionDisplayRange.live(startRetentionTime, stopRetentionTime, minSignal, maxSignal, planned, prior);
		/*
		 * The selection's X range is which scans ChemClipse copies into the
		 * series. A window past the last point makes getScanNumber return 0
		 * and the series stops after the first seconds. Keep every scan here.
		 * applyChartRange paints the wider time window on the axis.
		 */
		minSignal = axis.yMin();
		maxSignal = axis.yMax();
		selection.setRanges(startRetentionTime, stopRetentionTime, minSignal, maxSignal, false);
		if(selection instanceof IChromatogramSelectionCSD chromatogramSelectionCSD && latestScan != null) {
			chromatogramSelectionCSD.setSelectedScan(latestScan, false);
		}
		return axis;
	}
}
