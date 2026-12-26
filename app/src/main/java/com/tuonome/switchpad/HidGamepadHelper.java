package com.tuonome.switchpad;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

@SuppressLint("MissingPermission")
public class HidGamepadHelper {

    public interface ConnectionListener {
        void onStatusChanged(String status, boolean connected);
    }

    // Descrittore HID standard a 8 byte pari (compatibile al 100% con Windows e Android)
    private static final byte[] HID_REPORT_DESC = new byte[] {
        0x05, 0x01,        // Usage Page (Generic Desktop)
        0x09, 0x05,        // Usage (Game Pad)
        (byte) 0xA1, 0x01, // Collection (Application)
        (byte) 0x85, 0x01, //   Report ID (1)

        // Byte 0-1: 16 Pulsanti
        0x05, 0x09,        //   Usage Page (Button)
        0x19, 0x01,        //   Usage Minimum (Button 1)
        0x29, 0x10,        //   Usage Maximum (Button 16)
        0x15, 0x00,        //   Logical Minimum (0)
        0x25, 0x01,        //   Logical Maximum (1)
        0x75, 0x01,        //   Report Size (1)
        (byte) 0x95, 0x10, //   Report Count (16)
        (byte) 0x81, 0x02, //   Input (Data, Var, Abs)

        // Byte 2: Hat Switch (4 bit) + 4 bit padding
        0x05, 0x01,        //   Usage Page (Generic Desktop)
        0x09, 0x39,        //   Usage (Hat switch)
        0x15, 0x00,        //   Logical Minimum (0)
        0x25, 0x07,        //   Logical Maximum (7)
        0x35, 0x00,        //   Physical Minimum (0)
        0x46, 0x3B, 0x01,  //   Physical Maximum (315)
        0x65, 0x14,        //   Unit (Eng Rot: Angular Pos)
        0x75, 0x04,        //   Report Size (4)
        (byte) 0x95, 0x01, //   Report Count (1)
        (byte) 0x81, 0x42, //   Input (Data, Var, Abs, Null State)
        0x75, 0x04,        //   Report Size (4) - Padding
        (byte) 0x95, 0x01, //   Report Count (1)
        (byte) 0x81, 0x03, //   Input (Const, Var, Abs)

        // Byte 3: 1 byte padding di allineamento
        0x75, 0x08,        //   Report Size (8)
        (byte) 0x95, 0x01, //   Report Count (1)
        (byte) 0x81, 0x03, //   Input (Const, Var, Abs)

        // Byte 4-7: 4 Assi Analogici (X, Y = Levetta Sx | Z, Rz = Levetta Dx)
        0x05, 0x01,        //   Usage Page (Generic Desktop)
        0x09, 0x30,        //   Usage (X)
        0x09, 0x31,        //   Usage (Y)
        0x09, 0x32,        //   Usage (Z)
        0x09, 0x35,        //   Usage (Rz)
        0x15, (byte) 0x81, //   Logical Minimum (-127)
        0x25, 0x7F,        //   Logical Maximum (127)
        0x75, 0x08,        //   Report Size (8)
        (byte) 0x95, 0x04, //   Report Count (4)
        (byte) 0x81, 0x02, //   Input (Data, Var, Abs)

        (byte) 0xC0        // End Collection
    };

    public static final int BTN_Y_SALTA    = 1 << 0;  // Button 1  -> A
    public static final int BTN_A_ABBASSA  = 1 << 1;  // Button 2  -> B
    public static final int BTN_DITO_RIC   = 1 << 3;  // Button 4  -> X (Raccogli / Ricarica)
    public static final int BTN_G_PICCONE  = 1 << 4;  // Button 5  -> Y (Piccone)
    public static final int BTN_CAVALLO_L  = 1 << 6;  // Button 7  -> L1 (Arma sx)
    public static final int BTN_REGINA_R   = 1 << 7;  // Button 8  -> R1 (Arma dx)
    public static final int BTN_6_MIRA     = 1 << 8;  // Button 9  -> L2 (Mira)
    public static final int BTN_7_SPARA    = 1 << 9;  // Button 10 -> R2 (Spara)
    public static final int BTN_MAPPA      = 1 << 10; // Button 11 -> Select / Mappa
    public static final int BTN_MENU       = 1 << 11; // Button 12 -> Start / Menu
    public static final int BTN_L3         = 1 << 13; // Button 14 -> Click levetta sx
    public static final int BTN_R3         = 1 << 14; // Button 15 -> Click levetta dx

    public static final int BTN_DPAD_UP    = 1 << 16;
    public static final int BTN_DPAD_DOWN  = 1 << 17;
    public static final int BTN_DPAD_LEFT  = 1 << 18;
    public static final int BTN_DPAD_RIGHT = 1 << 19;

    private final BluetoothAdapter btAdapter;
    private BluetoothHidDevice hidDevice;
    private BluetoothDevice hostDevice;
    private final ConnectionListener listener;

    private int buttonsState = 0;
    private int dpadState = 0;
    private byte leftX = 0, leftY = 0, rightX = 0, rightY = 0;

    
    public HidGamepadHelper(Context context, ConnectionListener listener) {
        this.listener = listener;
        this.btAdapter = BluetoothAdapter.getDefaultAdapter();
        if (btAdapter != null) {
            btAdapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE);
        }
    }

    private final BluetoothProfile.ServiceListener profileListener = new BluetoothProfile.ServiceListener() {
        @Override
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = (BluetoothHidDevice) proxy;
                BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                    "Pad di Irene",
                    "Pad Scacchi Custom",
                    "Custom",
                    (byte) 0x08,
                    HID_REPORT_DESC
                );
                hidDevice.registerApp(sdp, null, null, Executors.newSingleThreadExecutor(), callback);
            }
        }

        @Override
        public void onServiceDisconnected(int profile) {
            hidDevice = null;
        }
    };

    private final BluetoothHidDevice.Callback callback = new BluetoothHidDevice.Callback() {
        @Override
        public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean registered) {
            if (registered) {
                if (listener != null) {
                    listener.onStatusChanged("Tocca qui per connettere il Tablet", false);
                }
                if (pluggedDevice != null && hidDevice != null) {
                    hidDevice.connect(pluggedDevice);
                } else {
                    autoConnectFirstBonded();
                }
            } else {
                if (listener != null) {
                    listener.onStatusChanged("Attiva il Bluetooth!", false);
                }
            }
        }

        @Override
        public void onConnectionStateChanged(BluetoothDevice device, int state) {
            if (state == BluetoothProfile.STATE_CONNECTING) {
                if (listener != null) listener.onStatusChanged("Connessione a " + device.getName() + "...", false);
            } else if (state == BluetoothProfile.STATE_CONNECTED) {
                hostDevice = device;
                if (listener != null) listener.onStatusChanged("Connesso a " + device.getName() + " \u265F", true);
            } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                hostDevice = null;
                if (listener != null) listener.onStatusChanged("Disconnesso — Tocca qui per ricollegare", false);
            }
        }
    };

    public List<BluetoothDevice> getBondedDevices() {
        List<BluetoothDevice> list = new ArrayList<>();
        if (btAdapter != null && btAdapter.isEnabled()) {
            Set<BluetoothDevice> bonded = btAdapter.getBondedDevices();
            if (bonded != null) {
                list.addAll(bonded);
            }
        }
        return list;
    }

    public void autoConnectFirstBonded() {
        List<BluetoothDevice> devices = getBondedDevices();
        if (!devices.isEmpty() && hidDevice != null) {
            for (BluetoothDevice d : devices) {
                if (d.getName() != null && (d.getName().toLowerCase().contains("tab") || d.getName().toLowerCase().contains("pad") || d.getName().toLowerCase().contains("samsung"))) {
                    connectToDevice(d);
                    return;
                }
            }
            connectToDevice(devices.get(0));
        }
    }

    public void connectToDevice(BluetoothDevice device) {
        if (hidDevice != null && device != null) {
            if (hostDevice != null) {
                hidDevice.disconnect(hostDevice);
            }
            hidDevice.connect(device);
        }
    }

    public void setLeftStick(byte x, byte y) {
        this.leftX = x;
        this.leftY = y;
        sendReport();
    }

    public void setRightStick(byte x, byte y) {
        this.rightX = x;
        this.rightY = y;
        sendReport();
    }

    public void setButton(int buttonMask, boolean pressed) {
        if ((buttonMask & 0xFFFF0000) != 0) {
            if (pressed) dpadState |= buttonMask;
            else dpadState &= ~buttonMask;
        } else {
            if (pressed) buttonsState |= buttonMask;
            else buttonsState &= ~buttonMask;
        }
        sendReport();
    }

    private byte getHatValue() {
        boolean up    = (dpadState & BTN_DPAD_UP) != 0;
        boolean down  = (dpadState & BTN_DPAD_DOWN) != 0;
        boolean left  = (dpadState & BTN_DPAD_LEFT) != 0;
        boolean right = (dpadState & BTN_DPAD_RIGHT) != 0;

        if (up && right) return 1;
        if (down && right) return 3;
        if (down && left) return 5;
        if (up && left) return 7;
        if (up) return 0;
        if (right) return 2;
        if (down) return 4;
        if (left) return 6;
        return 8;
    }

    private void sendReport() {
        if (hidDevice != null && hostDevice != null) {
            byte[] report = new byte[] {
                (byte) (buttonsState & 0xFF),
                (byte) ((buttonsState >> 8) & 0xFF),
                (byte) (getHatValue() & 0x0F),
                0x00,
                leftX,
                leftY,
                rightX,
                rightY
            };
            hidDevice.sendReport(hostDevice, 1, report);
        }
    }

    public void cleanup() {
        if (btAdapter != null && hidDevice != null) {
            hidDevice.unregisterApp();
            btAdapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice);
        }
    }
}




