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

import java.io.IOException;
import java.util.HashMap;
import java.util.logging.Logger;

import gde.GDE;
import gde.comm.DeviceCommPort;
import gde.data.Channel;
import gde.data.Channels;
import gde.data.RecordSet;
import gde.device.smmodellbau.unitest2.MessageIds;
import gde.exception.ApplicationConfigurationException;
import gde.exception.DataInconsitsentException;
import gde.exception.SerialPortException;
import gde.exception.TimeOutException;
import gde.log.Level;
import gde.messages.Messages;
import gde.ui.DataExplorer;
import gde.utils.TimeLine;
import gde.utils.WaitTimer;

/**
 * Thread implementation to gather data from UniLog device
 * @author Winfied Brügmann
 */
public class UniTest2LiveGatherer extends Thread {
	final static Logger			log													= Logger.getLogger(UniTest2LiveGatherer.class.getName());

	final DataExplorer			application;
	final UniTest2SerialPort	serialPort;
	final UniTest2						device;	
	final Channels					channels;
	final Channel						channel;
	final Integer						channelNumber;
	int											timeStep_ms;
	boolean									isPortOpenedByLiveGatherer	= false;
	boolean 								isSwitchedRecordSet 				= false;
	boolean									isGatheredRecordSetVisible	= true;


	// offsets and factors are constant over thread live time
	final HashMap<String, Double> calcValues = new HashMap<String, Double>();

	/**
	 * @param useDialog 
	 * @throws Exception 
	 */
	public UniTest2LiveGatherer(DataExplorer currentApplication, UniTest2 useDevice, UniTest2SerialPort useSerialPort) throws Exception {
		super("liveDataGatherer");
		this.application = currentApplication;
		this.device = useDevice;
		this.serialPort = useSerialPort;
		this.channels = Channels.getInstance();
		this.channelNumber = this.application.getActiveChannelNumber();
		this.channel = this.channels.get(this.channelNumber);
	}

	@Override
	public void run() {
		int measurementCount = 0;
		byte[] receiveDataBuffer;
		try {
			if (!this.serialPort.isConnected()) {
				this.serialPort.open();
				this.isPortOpenedByLiveGatherer = true;
			}
			while (this.serialPort.cleanInputStream() > 0)
				;
		}
		catch (SerialPortException e) {
			this.application.openMessageDialogAsync(Messages.getString(gde.messages.MessageIds.GDE_MSGE0015, new Object[] { e.getClass().getSimpleName() + GDE.STRING_BLANK_COLON_BLANK + e.getMessage()}));
			return;
		}
		catch (ApplicationConfigurationException e) {
			this.application.openMessageDialog(Messages.getString(gde.messages.MessageIds.GDE_MSGE0010));
			GDE.display.asyncExec(new Runnable() {
				public void run() {
					UniTest2LiveGatherer.this.application.getDeviceSelectionDialog().open();
				}
			});
			return;
		}
		catch (Throwable t) {
			log.log(Level.SEVERE, t.getMessage(), t);
			this.application.openMessageDialogAsync(Messages.getString(gde.messages.MessageIds.GDE_MSGE0015, new Object[] { t.getClass().getSimpleName() + GDE.STRING_BLANK_COLON_BLANK + t.getMessage()}));
			return;
		}

		this.channels.switchChannel(this.channel.getName());

		// prepare timed data gatherer thread
		String recordSetKey = this.channel.getNextRecordSetNumber() + this.device.getRecordSetStemNameReplacement();

		this.channel.put(recordSetKey, RecordSet.createRecordSet(recordSetKey, this.device, this.channelNumber, true, false, true));
		if (log.isLoggable(Level.FINE)) log.log(Level.FINE, recordSetKey + " created for channel " + this.channel.getName()); //$NON-NLS-1$
		RecordSet recordSet = this.channel.get(recordSetKey);
		this.channel.applyTemplateBasics(recordSetKey);
		final int[] points = new int[recordSet.size()];
		final UniTest2 usedDevice = this.device;

		this.serialPort.isInterruptedByUser = false;
		try {
			while (!this.serialPort.isInterruptedByUser) {
				try {
					// prepare the data for adding to record set
					if (log.isLoggable(Level.FINE)) log.log(Level.FINE, "recordSetKey = " + recordSetKey + " channelKonfigKey = " + recordSet.getChannelConfigName()); //$NON-NLS-1$ //$NON-NLS-2$

					receiveDataBuffer = UniTest2LiveGatherer.this.serialPort.queryLiveData();
					
					//read time from live answer and convert to correct value in milliseconds
					String[] liveData = new String(receiveDataBuffer).split(GDE.STRING_EMPTY + this.device.getDataBlockSeparator().value());
					if (liveData.length <= 1) { //no data received
						WaitTimer.delay(500);
						continue;
					}
					long time_ms = Long.parseLong(liveData[0].trim().replace(GDE.STRING_COMMA, GDE.STRING_EMPTY)) * 100;
					int dataSetNumber = Integer.parseInt(liveData[1].trim());
					log.log(Level.OFF, "time_ms = " + time_ms + " data set = " + dataSetNumber + " / " +this.channel.getNextRecordSetNumber());
					
					if (time_ms == 0 && dataSetNumber == this.channel.getNextRecordSetNumber()) {
						this.device.makeInActiveDisplayable(recordSet);
						recordSet.syncScaleOfSyncableRecords();
						this.application.updateAllTabs(true, true);
						
						recordSetKey = this.channel.getNextRecordSetNumber() + this.device.getRecordSetStemNameReplacement();
						this.channel.put(recordSetKey, RecordSet.createRecordSet(recordSetKey, this.device, this.channelNumber, true, false, true));
						if (log.isLoggable(Level.FINE)) log.log(Level.FINE, recordSetKey + " created for channel " + this.channel.getName()); //$NON-NLS-1$
						recordSet = this.channel.get(recordSetKey);
						this.channel.applyTemplateBasics(recordSetKey);
						this.channel.switchRecordSet(recordSetKey);
					}
					
					recordSet.addPoints(usedDevice.convertDataBytes(points, receiveDataBuffer), time_ms);
					log.log(Level.TIME, "time = " + TimeLine.getFomatedTimeWithUnit(time_ms)); //$NON-NLS-1$

					// switch the active record set if the current record set is child of active channel
					if (!UniTest2LiveGatherer.this.isSwitchedRecordSet && UniTest2LiveGatherer.this.channel.getName().equals(UniTest2LiveGatherer.this.channels.getActiveChannel().getName())) {
						UniTest2LiveGatherer.this.channel.applyTemplateBasics(recordSetKey);
						UniTest2LiveGatherer.this.application.getMenuToolBar().addRecordSetName(recordSetKey);
						UniTest2LiveGatherer.this.channels.getActiveChannel().switchRecordSet(recordSetKey);
						UniTest2LiveGatherer.this.isSwitchedRecordSet = true;
					}

					if (++measurementCount % 10 == 0) {
						this.device.makeInActiveDisplayable(recordSet);
						this.application.updateAllTabs(true, true);
					}
					
					if (recordSet.isChildOfActiveChannel() && recordSet.equals(UniTest2LiveGatherer.this.channels.getActiveChannel().getActiveRecordSet())) {
						UniTest2LiveGatherer.this.application.updateAllTabs(false);
					}
				}
				catch (DataInconsitsentException e) {
					log.log(Level.SEVERE, e.getMessage(), e);
					String message = Messages.getString(gde.messages.MessageIds.GDE_MSGE0028, new Object[] { e.getClass().getSimpleName(), e.getMessage() });
					cleanup(recordSetKey, message);
					return;
				}
				catch (TimeOutException e) {
					log.log(Level.WARNING, e.getMessage(), e);
					WaitTimer.delay(500);
				}
				catch (IOException e) {
					log.log(Level.SEVERE, e.getMessage(), e);
					String message = Messages.getString(gde.messages.MessageIds.GDE_MSGE0022, new Object[] { e.getClass().getSimpleName(), e.getMessage() })
							+ System.getProperty("line.separator") + Messages.getString(MessageIds.GDE_MSGW2500); //$NON-NLS-1$ 
					this.application.openMessageDialog(message);
					return;
				}
				catch (Throwable e) {
					log.log(Level.SEVERE, e.getMessage(), e);
					String message = e.getClass().getSimpleName() + " - " + e.getMessage(); //$NON-NLS-1$ 
					this.application.openMessageDialog(message);
					return;
				}
				this.device.makeInActiveDisplayable(recordSet);
				this.application.updateAllTabs(true, true);
			}
			this.device.makeInActiveDisplayable(recordSet);
			this.application.updateAllTabs(true, true);
			if (log.isLoggable(Level.FINE)) log.log(Level.FINE, "======> exit"); //$NON-NLS-1$
		}
		catch (Exception e) {
			log.log(Level.WARNING, e.getMessage(), e);
		}
		finally {
			cleanup(recordSetKey, null);
			if (this.device.getDialog() != null) {
				GDE.display.asyncExec(new Runnable() {
					public void run() {
						UniTest2LiveGatherer.this.device.configureSerialPortMenu(DeviceCommPort.ICON_SET_START_STOP, Messages.getString(MessageIds.GDE_MSGT2500), Messages.getString(MessageIds.GDE_MSGT2501));
					}
				});
			}
		}
	}

	/**
	 * cleanup all allocated resources and display the message
	 * @param recordSetKey
	 * @param message
	 */
	private void cleanup(final String recordSetKey, String message) {
		this.serialPort.isInterruptedByUser = true;
		if (this.isPortOpenedByLiveGatherer) {
			this.serialPort.close();
		}
		
		if (this.channel.get(recordSetKey) != null) {
			if (message != null) { 
				this.channel.get(recordSetKey).clear();
				this.channel.remove(recordSetKey);
			}
			this.application.getMenuToolBar().updateRecordSetSelectCombo();
			this.application.updateStatisticsData();
			this.application.updateDataTable(recordSetKey, true);
			if (message != null && message.length() > 5) {
				this.application.openMessageDialog(message);
			}
		}
	}

	/**
	 * stop data gathering
	 */
	public synchronized void stopDataGathering() {
		this.serialPort.isInterruptedByUser = true;
	}
}
