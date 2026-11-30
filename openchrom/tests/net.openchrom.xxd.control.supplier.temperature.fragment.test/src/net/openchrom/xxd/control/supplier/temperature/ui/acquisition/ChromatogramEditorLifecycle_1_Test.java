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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.chemclipse.csd.model.core.IChromatogramCSD;
import org.eclipse.chemclipse.csd.model.core.selection.ChromatogramSelectionCSD;
import org.eclipse.chemclipse.ux.extension.xxd.ui.Activator;
import org.eclipse.chemclipse.ux.extension.xxd.ui.preferences.PreferenceSupplier;
import org.eclipse.chemclipse.ux.extension.xxd.ui.swt.editors.ExtendedChromatogramUI;
import org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtchart.IAxis;
import org.eclipse.swtchart.ISeries;
import org.eclipse.swtchart.Range;
import org.junit.jupiter.api.Test;

public class ChromatogramEditorLifecycle_1_Test {

	@Test
	public void seriesStyleAndUserViewportSurviveNativeRefreshesAndReset() {

		IPreferenceStore preferences = Activator.getDefault().getPreferenceStore();
		boolean originalArea = preferences.getBoolean(PreferenceSupplier.P_ENABLE_CHROMATOGRAM_AREA);
		preferences.setValue(PreferenceSupplier.P_ENABLE_CHROMATOGRAM_AREA, true);
		boolean ownDisplay = !org.eclipse.ui.PlatformUI.isWorkbenchRunning();
		Display display = ownDisplay ? new Display() : Display.getDefault();
		Shell shell = new Shell(display);
		shell.setLayout(new FillLayout());
		shell.setSize(1100, 700);
		try {
			ExtendedChromatogramUI editor = new ExtendedChromatogramUI(shell, SWT.NONE, null);
			IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(List.of( //
					new AcquisitionPoint(0, 40f), new AcquisitionPoint(100, 40f), new AcquisitionPoint(200, 40f), //
					new AcquisitionPoint(300, 40f), new AcquisitionPoint(400, 40f), new AcquisitionPoint(500, 40f)));
			ChromatogramSelectionCSD selection = new ChromatogramSelectionCSD(chromatogram);
			editor.updateChromatogramSelection(selection);
			MPart part = MBasicFactory.INSTANCE.createPart();
			part.setWidget(editor);
			shell.open();
			ChromatogramEditorNotifier.updateEditor(part, selection, false);
			pump(display);
			boolean initialArea = isAreaEnabled(editor);

			ISeries<?> initialSeries = chromatogramSeries(editor);
			ChromatogramEditorNotifier.updateEditor(part, selection, false);
			assertSame(initialSeries, chromatogramSeries(editor), "An unchanged timer tick must not delete and recreate the series");
			assertEquals(initialArea, isAreaEnabled(editor), "An unchanged timer tick must not change the series style");
			editor.update();
			assertEquals(initialArea, isAreaEnabled(editor), "Native updates must retain the series style");
			click(editor, "Reset the chromatogram");
			pump(display);
			assertEquals(initialArea, isAreaEnabled(editor), "Native reset must retain the series style");
			assertTrue(preferences.getBoolean(PreferenceSupplier.P_ENABLE_CHROMATOGRAM_AREA), "The editor must not change the global preference");

			AcquisitionTraceGeometry.SignalAxis axis = AcquisitionTraceGeometry.signalAxis(chromatogram.getMinSignal(), chromatogram.getMaxSignal());
			double yMin = axis.min();
			double yMax = axis.max();
			setViewport(editor, 100d, 200d, yMin, yMax);
			ChromatogramEditorNotifier.bindEditorViewport(part);
			AcquisitionChromatogramStore.appendPoint(chromatogram, new AcquisitionPoint(600, 40f));
			ChromatogramEditorNotifier.updateEditor(part, selection, false);
			assertViewport(editor, 500d, 600d, yMin, yMax);
			assertNativeSliderAtLatestViewport(editor);
			assertEquals(initialArea, isAreaEnabled(editor));

			ChromatogramEditorNotifier.bindEditorViewport(part);
			ChromatogramEditorNotifier.updateEditor(part, selection, true);
			assertViewport(editor, 500d, 600d, yMin, yMax);
			ISeries<?> stoppedSeries = chromatogramSeries(editor);
			ChromatogramEditorNotifier.updateEditor(part, selection, true);
			assertSame(stoppedSeries, chromatogramSeries(editor), "Repeated stop/save notifications must not rebuild an unchanged chart");
			assertEquals(initialArea, isAreaEnabled(editor));
			ChromatogramEditorNotifier.bindEditorViewport(part);
			assertEquals(initialArea, isAreaEnabled(editor));
			assertTrue(preferences.getBoolean(PreferenceSupplier.P_ENABLE_CHROMATOGRAM_AREA));
		} finally {
			preferences.setValue(PreferenceSupplier.P_ENABLE_CHROMATOGRAM_AREA, originalArea);
			shell.dispose();
			if(ownDisplay) {
				display.dispose();
			}
		}
	}

	@Test
	public void finalUpdateWithoutLiveBindingUsesFullDataRange() {

		boolean ownDisplay = !org.eclipse.ui.PlatformUI.isWorkbenchRunning();
		Display display = ownDisplay ? new Display() : Display.getDefault();
		Shell shell = new Shell(display);
		shell.setLayout(new FillLayout());
		shell.setSize(1100, 700);
		try {
			ExtendedChromatogramUI editor = new ExtendedChromatogramUI(shell, SWT.NONE, null);
			IChromatogramCSD chromatogram = AcquisitionChromatogramStore.fromPoints(List.of( //
					new AcquisitionPoint(0, 40f), new AcquisitionPoint(100, 40f), new AcquisitionPoint(200, 40f), //
					new AcquisitionPoint(300, 40f), new AcquisitionPoint(400, 40f), new AcquisitionPoint(500, 40f)));
			ChromatogramSelectionCSD selection = new ChromatogramSelectionCSD(chromatogram);
			editor.updateChromatogramSelection(selection);
			MPart part = MBasicFactory.INSTANCE.createPart();
			part.setWidget(editor);
			shell.open();
			setViewport(editor, 0d, 100d, 39d, 39.5d);
			ChromatogramEditorNotifier.updateEditor(part, selection, true);
			AcquisitionTraceGeometry.SignalAxis axis = AcquisitionTraceGeometry.signalAxis(chromatogram.getMinSignal(), chromatogram.getMaxSignal());
			assertViewport(editor, chromatogram.getStartRetentionTime(), chromatogram.getStopRetentionTime(), axis.min(), axis.max());
		} finally {
			shell.dispose();
			if(ownDisplay) {
				display.dispose();
			}
		}
	}

	private Runnable restoreApplication;

	@org.junit.jupiter.api.BeforeEach
	void installApplication() throws ReflectiveOperationException {

		restoreApplication = installTestApplication();
	}

	@org.junit.jupiter.api.AfterEach
	void restoreApplicationContext() {

		if(restoreApplication != null) {
			restoreApplication.run();
			restoreApplication = null;
		}
	}

	private static Runnable installTestApplication() throws ReflectiveOperationException {

		java.lang.reflect.Field singletonField = org.eclipse.chemclipse.support.ui.activator.ContextAddon.class.getDeclaredField("contextAddon");
		singletonField.setAccessible(true);
		Object previous = singletonField.get(null);
		org.eclipse.e4.ui.model.application.MApplication application = org.eclipse.e4.ui.model.application.MApplicationFactory.INSTANCE.createApplication();
		org.eclipse.e4.ui.model.application.ui.basic.MWindow window = org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory.INSTANCE.createWindow();
		org.eclipse.e4.ui.model.application.ui.menu.MMenu mainMenu = org.eclipse.e4.ui.model.application.ui.menu.MMenuFactory.INSTANCE.createMenu();
		window.setMainMenu(mainMenu);
		application.getChildren().add(window);
		String[] menuIds = {"org.eclipse.chemclipse.ux.extension.ui.menu.chromatogram", "org.eclipse.chemclipse.ux.extension.ui.menu.peak", "org.eclipse.chemclipse.ux.extension.ui.menu.scan"};
		String[][] childMenuIds = {
				{".baselinedetector", ".calculators", ".classifier", ".export", ".filter", ".identifier", ".integrator", ".reports"},
				{".detector", ".export", ".filter", ".identifier", ".integrators", ".ms.filter", ".quantifier"},
				{".filter", ".identifier", ".ms.filter"}
		};
		for(int i = 0; i < menuIds.length; i++) {
			org.eclipse.e4.ui.model.application.ui.menu.MMenu parent = org.eclipse.e4.ui.model.application.ui.menu.MMenuFactory.INSTANCE.createMenu();
			parent.setElementId(menuIds[i]);
			mainMenu.getChildren().add(parent);
			for(String suffix : childMenuIds[i]) {
				org.eclipse.e4.ui.model.application.ui.menu.MMenu child = org.eclipse.e4.ui.model.application.ui.menu.MMenuFactory.INSTANCE.createMenu();
				child.setElementId(menuIds[i] + suffix);
				parent.getChildren().add(child);
			}
		}
		org.eclipse.e4.core.contexts.IEclipseContext applicationContext = org.eclipse.e4.core.contexts.EclipseContextFactory.getServiceContext(org.osgi.framework.FrameworkUtil.getBundle(org.eclipse.chemclipse.support.ui.activator.ContextAddon.class).getBundleContext());
		application.setContext(applicationContext);
		Object modelService = createImplementation("org.eclipse.e4.ui.workbench", "org.eclipse.e4.ui.internal.workbench.ModelServiceImpl", new Class<?>[] {org.eclipse.e4.core.contexts.IEclipseContext.class}, applicationContext);
		Object partService = createImplementation("org.eclipse.e4.ui.workbench", "org.eclipse.e4.ui.internal.workbench.PartServiceImpl", new Class<?>[] {org.eclipse.e4.ui.model.application.MApplication.class, org.eclipse.e4.ui.model.application.ui.basic.MWindow.class}, application, null);
		Object contextService = createImplementation("org.eclipse.e4.ui.services", "org.eclipse.e4.ui.internal.services.ContextContextService", new Class<?>[] {org.eclipse.e4.core.contexts.IEclipseContext.class}, applicationContext);
		applicationContext.set("org.eclipse.e4.ui.services.EContextService", contextService);
		org.eclipse.chemclipse.support.ui.activator.ContextAddon addon = new org.eclipse.chemclipse.support.ui.activator.ContextAddon();
		setField(addon, "application", application);
		setField(addon, "modelService", modelService);
		setField(addon, "partService", partService);
		addon.postConstruct();
		return () -> {
			try {
				singletonField.set(null, previous);
			} catch(IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		};
	}

	private static Object createImplementation(String bundleName, String className, Class<?>[] parameterTypes, Object... arguments) throws ReflectiveOperationException {

		org.osgi.framework.Bundle bundle = org.eclipse.core.runtime.Platform.getBundle(bundleName);
		assertNotNull(bundle, bundleName + " is required for the test application");
		return bundle.loadClass(className).getConstructor(parameterTypes).newInstance(arguments);
	}

	private static void setField(Object target, String name, Object value) throws ReflectiveOperationException {

		java.lang.reflect.Field field = org.eclipse.chemclipse.support.ui.activator.ContextAddon.class.getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static ISeries<?> chromatogramSeries(ExtendedChromatogramUI editor) {

		return editor.getChromatogramChart().getBaseChart().getSeriesSet().getSeries(ExtendedChromatogramUI.SERIES_ID_CHROMATOGRAM);
	}

	private static boolean isAreaEnabled(ExtendedChromatogramUI editor) {

		return ((org.eclipse.swtchart.ILineSeries<?>)chromatogramSeries(editor)).isAreaEnabled();
	}

	private static void setViewport(ExtendedChromatogramUI editor, double xMin, double xMax, double yMin, double yMax) {

		IAxis xAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getXAxis(0);
		IAxis yAxis = editor.getChromatogramChart().getBaseChart().getAxisSet().getYAxis(0);
		xAxis.setRange(new Range(xMin, xMax));
		yAxis.setRange(new Range(yMin, yMax));
	}

	private static void assertViewport(ExtendedChromatogramUI editor, double xMin, double xMax, double yMin, double yMax) {

		Range x = editor.getChromatogramChart().getBaseChart().getAxisSet().getXAxis(0).getRange();
		Range y = editor.getChromatogramChart().getBaseChart().getAxisSet().getYAxis(0).getRange();
		assertEquals(xMin, x.lower, 0.001d);
		assertEquals(xMax, x.upper, 0.001d);
		assertEquals(yMin, y.lower, 0.001d);
		assertEquals(yMax, y.upper, 0.001d);
	}

	private static void assertNativeSliderAtLatestViewport(ExtendedChromatogramUI editor) {

		org.eclipse.swt.widgets.Slider slider = findHorizontalSlider(editor);
		assertNotNull(slider, "Native horizontal slider is missing");
		assertTrue(slider.getVisible(), "Native horizontal slider must stay visible");
		Range viewport = editor.getChromatogramChart().getBaseChart().getAxisSet().getXAxis(0).getRange();
		double minX = editor.getChromatogramChart().getBaseChart().getMinX();
		double maxX = editor.getChromatogramChart().getBaseChart().getMaxX();
		assertTrue(maxX > minX);
		int expected = (int)Math.round((viewport.lower - minX) / (maxX - minX) * 1_000_000d);
		assertEquals(expected, slider.getSelection(), "The native slider must follow the latest right-hand viewport");
	}

	private static org.eclipse.swt.widgets.Slider findHorizontalSlider(Composite root) {

		for(Control child : root.getChildren()) {
			if(child instanceof org.eclipse.swt.widgets.Slider slider && (slider.getStyle() & SWT.HORIZONTAL) != 0) {
				return slider;
			}
			if(child instanceof Composite composite) {
				org.eclipse.swt.widgets.Slider found = findHorizontalSlider(composite);
				if(found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static Button findButton(Composite root, String tooltip) {

		for(Control child : root.getChildren()) {
			if(child instanceof Button button && tooltip.equals(button.getToolTipText())) {
				return button;
			}
			if(child instanceof Composite composite) {
				Button found = findButton(composite, tooltip);
				if(found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static void click(ExtendedChromatogramUI editor, String tooltip) {

		Button button = findButton(editor, tooltip);
		assertNotNull(button, "Missing button: " + tooltip);
		button.notifyListeners(SWT.Selection, new Event());
	}

	private static void pump(Display display) {

		long end = System.currentTimeMillis() + 150L;
		while(System.currentTimeMillis() < end) {
			if(!display.readAndDispatch()) {
				display.timerExec(20, () -> {
				});
				display.sleep();
			}
		}
	}
}
