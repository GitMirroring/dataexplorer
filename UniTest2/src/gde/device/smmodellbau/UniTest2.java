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

import java.io.FileNotFoundException;
import java.util.HashMap;
import java.util.Vector;
import java.util.logging.Logger;

import javax.xml.bind.JAXBException;

import gde.GDE;
import gde.comm.DeviceCommPort;
import gde.config.Settings;
import gde.data.Channel;
import gde.data.Channels;
import gde.data.Record;
import gde.data.RecordSet;
import gde.device.DataBlockType;
import gde.device.DeviceConfiguration;
import gde.device.IDevice;
import gde.device.InputTypes;
import gde.device.MeasurementPropertyTypes;
import gde.device.MeasurementType;
import gde.device.PropertyType;
import gde.device.smmodellbau.unitest2.MessageIds;
import gde.exception.ApplicationConfigurationException;
import gde.exception.DataInconsitsentException;
import gde.exception.SerialPortException;
import gde.io.LogViewReader;
import gde.log.Level;
import gde.messages.Messages;
import gde.ui.DataExplorer;
import gde.utils.StringHelper;

/**
 * base class around SM Modellbau UniTest2 multi-functional measurement device
 */
public class UniTest2 extends DeviceConfiguration implements IDevice {
	final static Logger			  log													= Logger.getLogger(UniTest2.class.getName());

	final DataExplorer				application;
	final Channels						channels;
	final UniTest2SerialPort	serialPort;
	final UniTest2Dialog			dialog;
	
	protected UniTest2LiveGatherer liveThread;

	protected boolean								isFileIO		= false;
	protected boolean								isSerialIO	= false;
	
	public static final String	LOV_N_100_W = "n100W="; //$NON-NLS-1$
	public static final String	LOV_CURRENT_OFFSET = "Stromoffset="; //$NON-NLS-1$
	public static final String	LOV_NUMBER_MOTOR = "AnzahlMotoren="; //$NON-NLS-1$
	public static final String	LOV_NUMBER_CELLS = "AnzahlZellen="; //$NON-NLS-1$
	public static final String	LOV_RPM2_FACTOR = "DrehzahlFaktor="; //$NON-NLS-1$
	public static final String	LOV_CURRENT_INVERT = "StromInvertieren="; //$NON-NLS-1$
	public static final String	LOV_RPM_CHECKED = "RpmChecked="; //$NON-NLS-1$
	public static final String	LOV_RPM_NAME = "RpmName="; //$NON-NLS-1$
	public static final String	LOV_RPM_UNIT = "RpmEinheit="; //$NON-NLS-1$
	public static final String	LOV_RPM_OFFSET = "RpmOffset="; //$NON-NLS-1$
	public static final String	LOV_RPM_FACTOR = "RpmFaktor="; //$NON-NLS-1$

	public final static String		NUMBER_CELLS							= MeasurementPropertyTypes.NUMBER_CELLS.value();
	public final static String		PROP_N_100_W							= MeasurementPropertyTypes.PROP_N_100_W.value();

	public final static String		IS_INVERT_CURRENT					= MeasurementPropertyTypes.IS_INVERT_CURRENT.value();
	public final static String		CURRENT_OFFSET						= IDevice.OFFSET;

	public final static String		NUMBER_MOTOR							= MeasurementPropertyTypes.NUMBER_MOTOR.value();
	public final static String		REVOLUTION_FACTOR					= MeasurementPropertyTypes.REVOLUTION_FACTOR.value();
	public final static String		RPM_FACTOR								= IDevice.FACTOR;

	/**
	 * @param xmlFileName
	 * @throws FileNotFoundException
	 * @throws JAXBException
	 */
	public UniTest2(String deviceProperties) throws FileNotFoundException, JAXBException {
		super(deviceProperties);
		// initializing the resource bundle for this device
		Messages.setDeviceResourceBundle("gde.device.smmodellbau.unitest2.messages", Settings.getInstance().getLocale(), this.getClass().getClassLoader()); //$NON-NLS-1$

		this.application = DataExplorer.getInstance();
		this.serialPort = this.application != null ? new UniTest2SerialPort(this, this.application) : new UniTest2SerialPort(this, null);
		this.channels = Channels.getInstance();
		this.dialog = new UniTest2Dialog(this.application.getShell(), this);
		
		if (this.application.getMenuToolBar() != null) {
			for (DataBlockType.Format format : this.getDataBlockType().getFormat()) {
				if (!isSerialIO) isSerialIO = format.getInputType() == InputTypes.SERIAL_IO;
			}
			if (isSerialIO) { //InputTypes.SERIAL_IO has higher relevance  
				this.configureSerialPortMenu(DeviceCommPort.ICON_SET_START_STOP, Messages.getString(MessageIds.GDE_MSGT2500), Messages.getString(MessageIds.GDE_MSGT2501));
			}
		}
	}

	/**
	 * @param deviceConfig
	 */
	public UniTest2(DeviceConfiguration deviceConfig) {
		super(deviceConfig);
		// initializing the resource bundle for this device
		Messages.setDeviceResourceBundle("gde.device.smmodellbau.unitest2.messages", Settings.getInstance().getLocale(), this.getClass().getClassLoader()); //$NON-NLS-1$

		this.application = DataExplorer.getInstance();
		this.serialPort = this.application != null ? new UniTest2SerialPort(this, this.application) : new UniTest2SerialPort(this, null);
		this.channels = Channels.getInstance();
		this.dialog = new UniTest2Dialog(this.application.getShell(), this);
		
		if (this.application.getMenuToolBar() != null) {
			for (DataBlockType.Format format : this.getDataBlockType().getFormat()) {
				if (!isSerialIO) isSerialIO = format.getInputType() == InputTypes.SERIAL_IO;
			}
			if (isSerialIO) { //InputTypes.SERIAL_IO has higher relevance  
				this.configureSerialPortMenu(DeviceCommPort.ICON_SET_START_STOP, Messages.getString(MessageIds.GDE_MSGT2500), Messages.getString(MessageIds.GDE_MSGT2501));
			}
		}
	}

	/**
	 * @return the dialog
	 */
	@Override
	public UniTest2Dialog getDialog() {
		return this.dialog;
	}

	/**
	 * load the mapping exist between lov file configuration keys and GDE keys
	 * @param lov2osdMap reference to the map where the key mapping has to be put
	 * @return lov2osdMap same reference as input parameter
	 */
	public HashMap<String, String> getLovKeyMappings(HashMap<String, String> lov2osdMap) {
		lov2osdMap.put(LOV_CURRENT_OFFSET, CURRENT_OFFSET + "=_" + "DOUBLE"); //$NON-NLS-1$ //$NON-NLS-2$
		lov2osdMap.put(LOV_CURRENT_INVERT, IS_INVERT_CURRENT	+ "=_" + "BOOLEAN"); //$NON-NLS-1$ //$NON-NLS-2$

		lov2osdMap.put(LOV_NUMBER_CELLS, NUMBER_CELLS + "=_" + "INTEGER"); //$NON-NLS-1$ //$NON-NLS-2$

		lov2osdMap.put(LOV_RPM_CHECKED, 	Record.IS_ACTIVE	+ "=_" + "BOOLEAN"); //$NON-NLS-1$ //$NON-NLS-2$
		//lov2osdMap.put(LOV_RPM_NAME, 			Record.NAME);
		//lov2osdMap.put(LOV_RPM_UNIT, 			Record.UNIT);
		lov2osdMap.put(LOV_RPM_OFFSET, 		IDevice.OFFSET 		+ "=_" + "DOUBLE"); //$NON-NLS-1$ //$NON-NLS-2$
		lov2osdMap.put(LOV_RPM_FACTOR, 		IDevice.FACTOR 		+ "=_" + "DOUBLE"); //$NON-NLS-1$ //$NON-NLS-2$
		lov2osdMap.put(LOV_NUMBER_MOTOR, 	NUMBER_MOTOR);
		lov2osdMap.put(LOV_RPM2_FACTOR, 	REVOLUTION_FACTOR + "=_" + "DOUBLE"); //$NON-NLS-1$ //$NON-NLS-2$
		lov2osdMap.put(LOV_N_100_W, 			PROP_N_100_W			+ "=_" + "INTEGER"); //$NON-NLS-1$ //$NON-NLS-2$
		
		return lov2osdMap;
	}

	/**
	 * convert record logview config data to GDE config keys into records section
	 * @param header reference to header data, contain all key value pairs
	 * @param lov2osdMap reference to the map where the key mapping
	 * @param channelNumber
	 * @return adapted record configuration as delimited string
	 */
	public String getConvertedRecordConfigurations(HashMap<String, String> header, HashMap<String, String> lov2osdMap, int channelNumber) {
		// TODO Auto-generated method stub
		return null;
	}

	/**
	 * get LogView data bytes size, as far as known modulo 16 and depends on the bytes received from device
	 */
	public int getLovDataByteSize() {
		return 76;
	}

	/**
	 * convert the device bytes into raw values, no calculation will take place here, see translateValue reverseTranslateValue
	 * inactive or to be calculated data point are filled with 0 and needs to be handles after words
	 * @param points pointer to integer array to be filled with converted data
	 * @param dataBuffer byte arrax with the data to be converted
	 */
	public int[] convertDataBytes(int[] points, byte[] dataBuffer) {
		log.log(Level.OFF, StringHelper.byte2CharString(dataBuffer, dataBuffer.length));
		String[] splitedData = new String(dataBuffer).split(GDE.STRING_EMPTY + this.getDataBlockSeparator().value());
		String[] splitedDataComma = new String(dataBuffer).split(",");
		if (splitedData.length <= 11 && splitedDataComma.length <= 8) {
			String tmpValue;
			for (int i = 2; i < splitedData.length - 1; ++i) {
				tmpValue = splitedData[i].replace(GDE.STRING_BLANK, GDE.STRING_EMPTY).replace(',', '.');
				try {
					points[i - 2] = tmpValue.length() != 0 ? (int) (Double.parseDouble(tmpValue) * 1000) : 0;
				}
				catch (NumberFormatException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}
			}
			log.log(Level.OFF, StringHelper.arrayToString(points));
		}
		else {
			log.log(Level.WARNING, "skip line" + StringHelper.arrayToString(splitedData));
		}
		return points;
	}

	/**
	 * add record data size points from file stream to each measurement
	 * it is possible to add only none calculation records if makeInActiveDisplayable calculates the rest
	 * do not forget to call makeInActiveDisplayable afterwards to calculate the missing data
	 * since this is a long term operation the progress bar should be updated to signal business to user
	 * @param recordSet
	 * @param dataBuffer
	 * @param doUpdateProgressBar
	 */
	public void addDataBufferAsRawDataPoints(RecordSet recordSet, byte[] dataBuffer, int recordDataSize, boolean doUpdateProgressBar) throws DataInconsitsentException {

		int dataBufferSize = GDE.SIZE_BYTES_INTEGER * recordSet.getNoneCalculationRecordNames().length;
		byte[] convertBuffer = new byte[dataBufferSize];
		int[] points = new int[recordSet.getNoneCalculationRecordNames().length];
		String sThreadId = String.format("%06d", Thread.currentThread().threadId()); //$NON-NLS-1$
		int progressCycle = 0;
		Vector<Integer> timeStamps = new Vector<Integer>(1, 1);
		if (doUpdateProgressBar) this.application.setProgress(progressCycle, sThreadId);

		int timeStampBufferSize = GDE.SIZE_BYTES_INTEGER * recordDataSize;
		byte[] timeStampBuffer = new byte[timeStampBufferSize];
		if (!recordSet.isTimeStepConstant()) {
			System.arraycopy(dataBuffer, 0, timeStampBuffer, 0, timeStampBufferSize);

			for (int i = 0; i < recordDataSize; i++) {
				timeStamps.add(((timeStampBuffer[0 + (i * 4)] & 0xff) << 24) + ((timeStampBuffer[1 + (i * 4)] & 0xff) << 16) + ((timeStampBuffer[2 + (i * 4)] & 0xff) << 8)
						+ ((timeStampBuffer[3 + (i * 4)] & 0xff) << 0));
			}
		}
		log.log(Level.FINE, timeStamps.size() + " timeStamps = " + timeStamps.toString()); //$NON-NLS-1$

		for (int i = 0; i < recordDataSize; i++) {
			log.log(Level.FINER, i + " i*dataBufferSize+timeStampBufferSize = " + i * dataBufferSize + timeStampBufferSize); //$NON-NLS-1$
			System.arraycopy(dataBuffer, i * dataBufferSize + timeStampBufferSize, convertBuffer, 0, dataBufferSize);

			//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Energy, 5=Temperature, 6=Analog A2, 7=WeightingForce 8=Power 9=Efficiency 10=cell_voltage
			for (int j = 0; j < points.length; j++) {
				points[j] = (((convertBuffer[0 + (j * 4)] & 0xff) << 24) + ((convertBuffer[1 + (j * 4)] & 0xff) << 16) + ((convertBuffer[2 + (j * 4)] & 0xff) << 8) + ((convertBuffer[3 + (j * 4)] & 0xff) << 0));
			}

			if (recordSet.isTimeStepConstant())
				recordSet.addNoneCalculationRecordsPoints(points);
			else
				recordSet.addNoneCalculationRecordsPoints(points, timeStamps.get(i) / 10.0);

			if (doUpdateProgressBar && i % 50 == 0) this.application.setProgress(((++progressCycle * 5000) / recordDataSize), sThreadId);
		}
		if (doUpdateProgressBar) this.application.setProgress(100, sThreadId);
		this.makeInActiveDisplayable(recordSet);
		recordSet.syncScaleOfSyncableRecords();
		}

	/**
	 * add record data size points from LogView data stream to each measurement, if measurement is calculation 0 will be added
	 * adaption from LogView stream data format into the device data buffer format is required
	 * do not forget to call makeInActiveDisplayable afterwards to calculate the missing data
	 * since this is a long term operation the progress bar should be updated to signal business to user
	 * @param recordSet
	 * @param dataBuffer
	 * @param recordDataSize
	 * @param doUpdateProgressBar
	 */
	public void addConvertedLovDataBufferAsRawDataPoints(RecordSet recordSet, byte[] dataBuffer, int recordDataSize, boolean doUpdateProgressBar) throws DataInconsitsentException {
		int deviceDataBufferSize = 71; // const.
		int lovDataSize = this.getLovDataByteSize();
		int[] points = new int[recordSet.getNoneCalculationRecordNames().length];
		String sThreadId = String.format("%06d", Thread.currentThread().threadId());
		int progressCycle = 0;
		int offset = 0;
		byte[] sizeBuffer = new byte[4];
		byte[] convertBuffer = new byte[lovDataSize];

		// none constant time steps
		if (doUpdateProgressBar) this.application.setProgress(progressCycle, sThreadId);
		byte[] timeBuffer = new byte[6];
		for (int i = 0; i < recordDataSize; i++) {
			System.arraycopy(dataBuffer, offset+4, timeBuffer, 0, timeBuffer.length);
			long timeStamp = Long.parseLong(new String(timeBuffer).trim().replace(GDE.STRING_COMMA, GDE.STRING_EMPTY)) * 100;
			log.log(Level.OFF, "timeStamp [msec] " + timeStamp);

			System.arraycopy(dataBuffer, offset, sizeBuffer, 0, 4);
			lovDataSize = 4 + LogViewReader.parse2Int(sizeBuffer);
			System.arraycopy(dataBuffer, offset + 4, convertBuffer, 0, deviceDataBufferSize);
			recordSet.addNoneCalculationRecordsPoints(convertDataBytes(points, convertBuffer), timeStamp);
			offset += lovDataSize;

			if (doUpdateProgressBar && i % 50 == 0) this.application.setProgress(((++progressCycle * 5000) / recordDataSize), sThreadId);
		}
		if (doUpdateProgressBar) this.application.setProgress(100, sThreadId);
		this.makeInActiveDisplayable(recordSet);
		recordSet.syncScaleOfSyncableRecords();
	}

	/**
	 * function to prepare a data table row of record set while translating available measurement values
	 * @return pointer to filled data table row with formated values
	 */
	public String[] prepareDataTableRow(RecordSet recordSet, String[] dataTableRow, int rowIndex) {

		try {
			int index = 0;
			for (final Record record : recordSet.getVisibleAndDisplayableRecordsForTable()) {
				double offset = record.getOffset(); // != 0 if curve has an defined offset
				double reduction = record.getReduction();
				double factor = record.getFactor(); // != 1 if a unit translation is required
				//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Energy, 5=Temperature, 6=Analog A2, 7=WeightingForce 8=Power 9=Efficiency 10=cell_voltage
				dataTableRow[index + 1] = record.getDecimalFormat().format((offset + ((record.realGet(rowIndex) / 1000.0) - reduction) * factor));
				++index;
			}
		}
		catch (RuntimeException e) {
			log.log(Level.SEVERE, e.getMessage(), e);
		}
		return dataTableRow;
		}

	/**
	 * function to translate measured value from a device to values represented
	 * @return double with the adapted value
	 */
	public double translateValue(Record record, double value) {

		double factor = record.getFactor(); // != 1 if a unit translation is required
		double offset = record.getOffset(); // != 0 if a unit translation is required
		double reduction = record.getReduction(); // != 0 if a unit translation is required

		//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Energy, 5=Temperature, 6=Analog A2, 7=WeightingForce 8=Power 9=Efficiency 10=cell_voltage
		double newValue = (value - reduction) * factor + offset;

		log.log(Level.FINE, "for " + record.getName() + " in value = " + value + " out value = " + newValue); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		return newValue;
		}

	/**
	 * function to reverse translate measured value from a device to values represented
	 * @return double with the adapted value
	 */
	public double reverseTranslateValue(Record record, double value) {
		double factor = record.getFactor(); // != 1 if a unit translation is required
		double offset = record.getOffset(); // != 0 if a unit translation is required
		double reduction = record.getReduction(); // != 0 if a unit translation is required

		//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Energy, 5=Temperature, 6=Analog A2, 7=WeightingForce 8=Power 9=Efficiency 10=cell_voltage
		double newValue = (value - offset) / factor + reduction;

		log.log(Level.FINE, "for " + record.getName() + " in value = " + value + " out value = " + newValue); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		return newValue;
	}

	/**
	 * function to calculate values for inactive record which need to be calculated
	 * at least an update of the graphics window should be included at the end of this method
	 */
	public void makeInActiveDisplayable(RecordSet recordSet) {
		//do not forget to make record displayable -> record.setDisplayable(true);
		//calculate the values required
		//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Energy, 5=Temperature, 6=Analog A2, 7=WeightingForce 8=Power 9=Efficiency 10=cell_voltage
		
		Record record = recordSet.get(8); //8=power
		if (log.isLoggable(Level.FINE))
			log.log(Level.FINE, "start data calculation for record = " + record.getName()); //$NON-NLS-1$
		record.setDisplayable(false);
		record.clear();
		Record recordVoltage = recordSet.get(0); // 0=voltage
		Record recordCurrent = recordSet.get(1); // 1=current
		for (int i = 0; i < recordVoltage.size(); i++) {
			record.add(Double.valueOf(1.0 * recordVoltage.get(i) * recordCurrent.get(i) / 1000.0).intValue());
			if (log.isLoggable(Level.FINEST)) log.log(Level.FINEST, "adding value = " + record.get(i)); //$NON-NLS-1$
		}
		if (recordVoltage.isDisplayable() && recordCurrent.isDisplayable()) {
			record.setDisplayable(true);
		}

		record = recordSet.get(9); // 9=efficiency
		if (log.isLoggable(Level.FINE)) log.log(Level.FINE, "start data calculation for record = " + record.getName()); //$NON-NLS-1$
		record.setDisplayable(false);
		record.clear();
		Record recordRevolution = recordSet.get(2); // 2=revolution
		Record recordPower = recordSet.get(8); // 8=Power [w]
		PropertyType property = record.getProperty(MeasurementPropertyTypes.PROP_N_100_W.value());
		int prop_n100W = property != null ? Integer.valueOf(property.getValue()) : 10000;
		property = recordRevolution.getProperty(MeasurementPropertyTypes.NUMBER_MOTOR.value());
		double numberMotor = property != null ? Double.valueOf(property.getValue()).doubleValue() : 1.0;
		//Record recordVoltage = recordSet.get(0); // 0=voltage
		//Record recordCurrent = recordSet.get(1); // 1=Current
		Record recordWeightingForce = recordSet.get(7); // 7=weighting_force
		double eta = 0.;
		for (int i = 0; i < recordRevolution.size(); i++) {
			if (i > 1 && recordRevolution.get(i) > 100000 && recordCurrent.get(i) > 1000) { //100 1/min && 3A
				if (prop_n100W == 99999) { // recordWeightingForce -> torque
					eta = (2 * Math.PI * (this.translateValue(recordWeightingForce, recordWeightingForce.get(i) / 1000.)) * (recordRevolution.get(i) / 1000.)) / ((recordVoltage.get(i) / 1000.) * (recordCurrent.get(i) / 1000.) * 60.);
					log.log(Level.INFO, String.format("(2 * %4.3f * %3.1fNcm * %5.0frpm) / (%3.1fV * %3.1fA * 60 * 100) = %4.2f", Math.PI, (this.translateValue(recordWeightingForce, recordWeightingForce.get(i) / 1000.)), (recordRevolution.get(i) / 1000.), (recordVoltage.get(i) / 1000.), (recordCurrent.get(i) / 1000.), eta));
				}
				else {
					double motorPower = Math.pow(((recordRevolution.get(i) / numberMotor) / 1000.0 * 4.64) / prop_n100W, 3) * 1000.0;
					eta = motorPower * 100.0 / recordPower.get(i);
					eta = eta > 100 && i > 1 ? record.get(i-1)/1000.0 : eta < 0 ? 0 : eta;
					if (log.isLoggable(Level.FINER))
						log.log(Level.FINER, String.format("current=%5.1f; recordRevolution=%5.0f; recordPower=%6.2f; motorPower=%6.2f eta=%5.1f", recordCurrent.get(i)/1000.0, recordRevolution.get(i)/1000.0, recordPower.get(i)/1000.0, motorPower/1000.0, eta));
				}
				record.add(Double.valueOf(eta * 1000).intValue());
				record.setDisplayable(true);
			}
			else record.add(0);
			if (log.isLoggable(Level.FINEST)) log.log(Level.FINEST, "adding value = " + record.get(i)); //$NON-NLS-1$
		}
		

		record = recordSet.get(10);// 10=votagePerCell
		if (log.isLoggable(Level.FINE))
			log.log(Level.FINE, "start data calculation for record = " + record.getName()); //$NON-NLS-1$
		record.setDisplayable(false);
		record.clear();
		recordVoltage = recordSet.get(0); // 0=voltage
		property = record.getProperty(MeasurementPropertyTypes.NUMBER_CELLS.value());
		int numberCells = property != null ? Integer.valueOf(property.getValue()) : 4;
		for (int i = 0; i < recordVoltage.size(); i++) {
			record.add(Double.valueOf(recordVoltage.get(i) / (double)numberCells).intValue());
			if (log.isLoggable(Level.FINEST)) log.log(Level.FINEST, "adding value = " + record.get(i)); //$NON-NLS-1$
		}
		if (recordVoltage.isDisplayable()) {
			record.setDisplayable(true);
		}

		this.updateVisibilityStatus(recordSet, true);
		this.application.updateStatisticsData();
	}

	/**
	 * check and update visibility status of all records according the available device configuration
	 * this function must have only implementation code if the device implementation supports different configurations
	 * where some curves are hided for better overview
	 * example: if device supports voltage, current and height and no sensors are connected to voltage and current
	 * it makes less sense to display voltage and current curves, if only height has measurement data
	 * at least an update of the graphics window should be included at the end of this method
	 */
	public void updateVisibilityStatus(RecordSet recordSet, boolean includeReasonableDataCheck) {
		int channelConfigNumber = recordSet.getChannelConfigNumber();
		int displayableCounter = 0;
		Record record;
		MeasurementType measurement;
		//0=Voltage, 1=Current, 2=RPM 3=Capacity, 4=Power, 5=temperature, 6=voltage A2, 7=force
		String[] measurementNames = this.getMeasurementNames(channelConfigNumber);
		// check if measurements isActive == false and set to isDisplayable == false
		for (int i = 0; i < recordSet.size(); ++i) {
			// since actual record names can differ from device configuration measurement names, match by ordinal
			record = recordSet.get(i);
			measurement = this.getMeasurement(channelConfigNumber, i);
			log.log(Level.OFF, record.getName() + " = " + measurementNames[i]); //$NON-NLS-1$

			// update active state and displayable state if configuration switched with other names
			if (record.isActive() != measurement.isActive()) {
				record.setActive(measurement.isActive());
				record.setVisible(measurement.isActive());
				record.setDisplayable(measurement.isActive());
				log.log(Level.OFF, "switch " + record.getName() + " to " + measurement.isActive()); //$NON-NLS-1$ //$NON-NLS-2$
			}
			if (includeReasonableDataCheck) {
				record.setDisplayable(record.hasReasonableData() && (measurement.isActive() || measurement.isCalculation()));
				log.log(Level.OFF, record.getName() + " ! hasReasonableData "); //$NON-NLS-1$
			}

			if (record.isActive() && record.isDisplayable()) {
				log.log(Level.OFF, "add to displayable counter: " + record.getName()); //$NON-NLS-1$
				++displayableCounter;
			}
		}
		log.log(Level.OFF, "displayableCounter = " + displayableCounter); //$NON-NLS-1$
		recordSet.setConfiguredDisplayable(displayableCounter);
	}

	/**
	 * query for all the property keys this device has in use
	 * - the property keys are used to filter serialized properties form OSD data file
	 * @return [offset, factor, reduction, number_cells, prop_n100W, ...]
	 */
	public String[] getUsedPropertyKeys() {
		return new String[] { IDevice.OFFSET, IDevice.FACTOR, IDevice.REDUCTION };
	}

	/**
	 * method toggle open close serial port or start/stop gathering data from device
	 * if the device does not use serial port communication this place could be used for other device related actions which makes sense here
	 * as example a file selection dialog could be opened to import serialized ASCII data
	 */
	public void open_closeCommPort() {

		if (this.serialPort != null) {
			if (!this.serialPort.isConnected()) {
				try {
					Channel activChannel = Channels.getInstance().getActiveChannel();
					if (activChannel != null) {
						this.liveThread = new UniTest2LiveGatherer(this.application, this, this.serialPort);
						this.liveThread.start();
					}
				}
				catch (SerialPortException e) {
					log.log(Level.SEVERE, e.getMessage(), e);
					this.application.openMessageDialog(Messages.getString(gde.messages.MessageIds.GDE_MSGE0015, new Object[] { e.getClass().getSimpleName() + GDE.STRING_BLANK_COLON_BLANK + e.getMessage() }));
				}
				catch (ApplicationConfigurationException e) {
					log.log(Level.SEVERE, e.getMessage(), e);
					this.application.openMessageDialog(Messages.getString(gde.messages.MessageIds.GDE_MSGE0010));
					this.application.getDeviceSelectionDialog().open();
				}
				catch (Throwable t) {
					log.log(Level.SEVERE, t.getMessage(), t);
				}
			}
			else {
				this.serialPort.setInterruptedByUser(true);
				if (this.serialPort.isConnected())
					this.serialPort.close();
			}
		}
		else {
			this.serialPort.setInterruptedByUser(true);
			if (this.serialPort.isConnected())
				this.serialPort.close();
		}
	}

}
