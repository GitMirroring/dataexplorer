/**************************************************************************************
  	This file is part of GNU DataExplorer.

    GNU DataExplorer is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    GNU DataExplorer is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with GNU DataExplorer.  If not, see <https://www.gnu.org/licenses/>.

    Copyright (c) 2026 Winfried Bruegmann
****************************************************************************************/
package gde.device.smmodellbau;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.events.VerifyEvent;
import org.eclipse.swt.events.VerifyListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.layout.RowData;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import gde.config.Settings;
import gde.device.DataTypes;
import gde.device.DeviceDialog;
import gde.utils.StringHelper;

public class UniTest2Dialog extends DeviceDialog {

	protected Shell	dialogShell;
	final Settings	settings;		// application configuration settings
	
	private Button btnSave, btnSchubmessung, btnDrehmomentmessung, n100WButton;

	/**
	 * Create the dialog.
	 * @param parent
	 * @param style
	 */
	public UniTest2Dialog(Shell parent, UniTest2 useDevice) {
		super(parent);
		setText("UniTest2 Configuration Dialog");
		this.settings = Settings.getInstance();
	}

	/**
	 * Open the dialog.
	 * @return the result
	 */
	public void open() {
		createContents();
		dialogShell.open();
		dialogShell.layout();
		Display display = getParent().getDisplay();
		while (!dialogShell.isDisposed()) {
			if (!display.readAndDispatch()) {
				display.sleep();
			}
		}
	}

	/**
	 * Create contents of the dialog.
	 */
	private void createContents() {
		this.shellAlpha = Settings.getInstance().getDialogAlphaValue();
		this.isAlphaEnabled = Settings.getInstance().isDeviceDialogAlphaEnabled();

		if (this.dialogShell == null || this.dialogShell.isDisposed()) {
			if (this.settings.isDeviceDialogsModal())
				this.dialogShell = new Shell(this.application.getShell(), SWT.DIALOG_TRIM | SWT.PRIMARY_MODAL);
			else if (this.settings.isDeviceDialogsOnTop())
				this.dialogShell = new Shell(this.application.getDisplay(), SWT.DIALOG_TRIM | SWT.ON_TOP);
			else
				this.dialogShell = new Shell(this.application.getDisplay(), SWT.DIALOG_TRIM);

			dialogShell.setSize(340, 480);
			dialogShell.setText(getText());
			dialogShell.setLayout(new RowLayout(SWT.VERTICAL));

			Group grpAnzahlMotoren = new Group(dialogShell, SWT.NONE);
			grpAnzahlMotoren.setLayout(new RowLayout(SWT.HORIZONTAL));
			grpAnzahlMotoren.setLayoutData(new RowData(315, SWT.DEFAULT));
			grpAnzahlMotoren.setToolTipText("Bei mehr als einem Motor Angabe als Teiler erforderlich");
			grpAnzahlMotoren.setText("Anzahl Motoren");

			Label lblGesamtEta = new Label(grpAnzahlMotoren, SWT.NONE);
			lblGesamtEta.setText("Gesamt eta /  ");

			Combo combo_1 = new Combo(grpAnzahlMotoren, SWT.BORDER);
			combo_1.setLayoutData(new RowData(50, SWT.DEFAULT));
			combo_1.setItems(new String[] { "1", "2", "3" });
			combo_1.select(0);

			Label numberMotorLabel = new Label(grpAnzahlMotoren, SWT.NONE);
			numberMotorLabel.setText(" = Motoren eta [%]");

			Group grpCaalculateEta = new Group(dialogShell, SWT.NONE);
			grpCaalculateEta.setLayoutData(new RowData(315, SWT.DEFAULT));
			grpCaalculateEta.setText("Wirkungsgrad mit Waage über");
			grpCaalculateEta.setLayout(new RowLayout(SWT.VERTICAL));

			btnSchubmessung = new Button(grpCaalculateEta, SWT.RADIO);
			btnSchubmessung.setToolTipText("Waage angeschlossen und Faktor erforderlich");
			btnSchubmessung.setText("Schubmessung mit Faktor");
			btnSchubmessung.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					btnSave.setEnabled(true);
					btnSchubmessung.setSelection(true);
					btnDrehmomentmessung.setSelection(false);
					n100WButton.setSelection(false);
				}
			});

			btnDrehmomentmessung = new Button(grpCaalculateEta, SWT.RADIO);
			btnDrehmomentmessung.setToolTipText("Waage angeschlossen und Hebel erforderlich");
			btnDrehmomentmessung.setText("Drehmomentmessung mit Hebel");
			btnDrehmomentmessung.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					btnSave.setEnabled(true);
					btnSchubmessung.setSelection(false);
					btnDrehmomentmessung.setSelection(true);
					n100WButton.setSelection(false);
				}
			});

			Group n100WGroup = new Group(dialogShell, SWT.NONE);
			n100WGroup.setLayoutData(new RowData(315, SWT.DEFAULT));
			n100WGroup.setToolTipText("Eingabe von n100W für den gewählten Propeller notwendig");
			n100WGroup.setText("Wirkungsgrad über n100W Wert");
			n100WGroup.setLayout(new RowLayout(SWT.HORIZONTAL));

			n100WButton = new Button(n100WGroup, SWT.RADIO);
			n100WButton.setBounds(10, 10, 80, 15);
			n100WButton.setText(" n100W ");
			n100WButton.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					btnSave.setEnabled(true);
					btnSchubmessung.setSelection(false);
					btnDrehmomentmessung.setSelection(false);
					n100WButton.setSelection(true);
				}
			});
			Text n100WText = new Text(n100WGroup, SWT.NONE);
			n100WText.setBounds(10, 10, 50, 20);
			n100WText.addVerifyListener(new VerifyListener() {
				
				@Override
				public void verifyText(VerifyEvent e) {
					e.doit = StringHelper.verifyTypedInput(DataTypes.INTEGER, e.text);
					if (e.doit) {
						btnSave.setEnabled(true);
					}
				}
			});
			Label n100WLabel = new Label(n100WGroup, SWT.NONE);
			n100WLabel.setText("[1/min]");
			n100WLabel.setBounds(10, 10, 50, 15);

			Group grpStromkorrektur = new Group(dialogShell, SWT.NONE);
			grpStromkorrektur.setLayoutData(new RowData(315, SWT.DEFAULT));
			grpStromkorrektur.setToolTipText("Beiim Anschluss des Antriebsakkus wird dder  Nullpunkt für die Strommessung gesetzt");
			grpStromkorrektur.setText("Stromkorrektur");

			Label informationLabel = new Label(grpStromkorrektur, SWT.WRAP);
			informationLabel.setText("UniTest2 muss eingeschaltet sein bevor der Antriebsakku angeschlossen wird, da beim Anschluss der Nullpunkt für die Strommessung gesetzt wird");
			informationLabel.setBounds(10, 10, 315, 70);

			Group grpNumberCells = new Group(dialogShell, SWT.NONE);
			grpNumberCells.setLayoutData(new RowData(315, SWT.DEFAULT));
			grpNumberCells.setToolTipText("Angabe erforderlich zur Berechnung der Zellenspannung");
			grpNumberCells.setText("Anzahl Zellen");
			grpNumberCells.setLayout(new RowLayout(SWT.HORIZONTAL));

			Label numberCellsLabel = new Label(grpNumberCells, SWT.NONE);
			numberCellsLabel.setText("Gesamtspannung /");

			Combo numberCellCombo = new Combo(grpNumberCells, SWT.BORDER);
			numberCellCombo.setItems(new String[] { "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12" });
			numberCellCombo.setLayoutData(new RowData(50, SWT.DEFAULT));
			numberCellCombo.select(3);
			numberCellCombo.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					btnSave.setEnabled(true);
				}
			});

			Label cellvoltageLabel = new Label(grpNumberCells, SWT.NONE);
			cellvoltageLabel.setText("= Zellenspannung [V]");

			Composite buttonComposite = new Composite(dialogShell, SWT.NONE);
			buttonComposite.setLayoutData(new RowData(315, SWT.DEFAULT));
			buttonComposite.setLayout(new GridLayout(3, true));
			Button btnLoadData = new Button(buttonComposite, SWT.NONE);
			btnLoadData.setText("Start Dateneinlesen");
			btnLoadData.setToolTipText("Öffnet den seriellen Port und wartet auf Daten vom Gerät");
			GridData gd_composite = new GridData(SWT.CENTER, SWT.TOP, true, false, 3, 1);
			btnLoadData.setLayoutData(gd_composite);
			btnLoadData.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					
				}
			});

			Button btnHelp = new Button(buttonComposite, SWT.NONE);
			btnHelp.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, false, 1, 1));
			btnHelp.setText("Hilfe");
			btnHelp.setToolTipText("Öffnet dden Hilfetext zum UniTest2");
			btnHelp.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					
				}
			});

			btnSave = new Button(buttonComposite, SWT.NONE);
			btnSave.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, false, 1, 1));
			btnSave.setText("Sichern");
			btnSave.setToolTipText("Sichert die eingegebenen Änderungen in der Geräte XML");
			btnSave.setEnabled(false);
			btnSave.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					
				}
			});

			Button btnCancel = new Button(buttonComposite, SWT.NONE);
			btnCancel.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, false, 1, 1));
			btnCancel.setText("Abbrechen");
			btnCancel.setToolTipText("Verwirft die Änderungen und schließt diesen Dialog");
			btnCancel.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent evt) {
					dialogShell.dispose();
				}
			});

			this.dialogShell.setLocation(getParent().toDisplay(getParent().getSize().x / 2 - 375, 10));
		}
		else {
			this.dialogShell.setVisible(true);
			this.dialogShell.setActive();
		}
	}
}
