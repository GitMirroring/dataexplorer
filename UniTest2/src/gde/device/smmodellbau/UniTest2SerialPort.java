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

import java.util.logging.Logger;

import gde.GDE;
import gde.comm.DeviceCommPort;
import gde.device.IDevice;
import gde.device.InputTypes;
import gde.log.Level;
import gde.messages.Messages;
import gde.ui.DataExplorer;
import gde.utils.StringHelper;

/**
 * 
 */
public class UniTest2SerialPort extends DeviceCommPort {
	final static Logger					log											= Logger.getLogger(UniTest2SerialPort.class.getName());

	private final UniTest2						device;
	private final int									DATA_LENGTH_BYTES;
	private final int									TIME_OUT_MS;
	private final int									STABLE_INDEX;
	private final byte[]							LINE_ENDING = new byte[2];
	private final String							separator;
	private final int 								numValues;


	/**
	 * @param currentDevice
	 * @param currentApplication
	 */
	public UniTest2SerialPort(IDevice currentDevice, DataExplorer currentApplication) {
		super(currentDevice, currentApplication);
		this.device = (UniTest2) currentDevice;
		DATA_LENGTH_BYTES = currentDevice.getDataBlockSize(InputTypes.SERIAL_IO);
		TIME_OUT_MS = currentDevice.getDeviceConfiguration().getReadTimeOut();
		STABLE_INDEX = currentDevice.getDeviceConfiguration().getReadStableIndex();
		LINE_ENDING[0] = currentDevice.getDataBlockEnding()[0];
		LINE_ENDING[1] = currentDevice.getDataBlockEnding()[1];
		this.separator = GDE.STRING_EMPTY + this.device.getDataBlockSeparator().value();
		this.numValues = this.device.getNumberOfMeasurements(1);
	}

	
	/**
	 * enable live data view, timer loop must gather the data which also handles open/close operations
	 * @return byte array with red data
	 * @throws Exception
	 */
	public synchronized byte[] queryLiveData() throws Exception {
		byte[] readBuffer = new byte[DATA_LENGTH_BYTES];
		
		if (this.isConnected()) {
			try {
				readBuffer = this.read(readBuffer, TIME_OUT_MS);				
				log.log(Level.OFF, StringHelper.byte2CharString(readBuffer, DATA_LENGTH_BYTES));
				if (new String(readBuffer).split(separator).length != this.numValues + 3)
					return queryLiveData();
			}
			catch (Exception e) {
				log.log(Level.SEVERE, e.getMessage(), e);
				throw e;
			}
		}
		else
			throw new Exception(Messages.getString(gde.messages.MessageIds.GDE_MSGE0031));

		return readBuffer;
	}

}
