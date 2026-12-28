/*
 * Copyright (C) 2019-2022 Federico Dossena
 *               2019 The MoKee Open Source Project
 *               2023 someone5678
 * SPDX-License-Identifier: GPL-3.0-or-later
 * License-Filename: LICENSE
 */

package com.android.bluetooth.bthelper;

import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.ParcelUuid;
import android.os.UserHandle;

import com.android.bluetooth.bthelper.pods.PodsService;

import java.util.HashSet;
import java.util.Set;

public class StartupReceiver extends BroadcastReceiver {

    public static final Set<ParcelUuid> PodsUUIDS = new HashSet<>();

    static {
        PodsUUIDS.add(ParcelUuid.fromString("74ec2172-0bad-4d01-8f77-997b2be0722a"));
        PodsUUIDS.add(ParcelUuid.fromString("2a72e02b-7b99-778f-014d-ad0b7221ec74"));
    }

    private static final String ACTION_AVRCP_CONNECTION_STATE_CHANGED =
            "android.bluetooth.a2dp.profile.action.AVRCP_CONNECTION_STATE_CHANGED";

    public static final Set<String> btActions = new HashSet<>();

    static {
        btActions.add(BluetoothA2dp.ACTION_ACTIVE_DEVICE_CHANGED);
        btActions.add(ACTION_AVRCP_CONNECTION_STATE_CHANGED);
        btActions.add(BluetoothA2dp.ACTION_CODEC_CONFIG_CHANGED);
        btActions.add(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
        btActions.add(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED);
        btActions.add(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        btActions.add(BluetoothAdapter.ACTION_STATE_CHANGED);
        btActions.add(BluetoothDevice.ACTION_ACL_CONNECTED);
        btActions.add(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        btActions.add(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        btActions.add(BluetoothDevice.ACTION_NAME_CHANGED);
        btActions.add(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED);
        btActions.add(BluetoothHeadset.ACTION_VENDOR_SPECIFIC_HEADSET_EVENT);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || context == null) return;
        final String action = intent.getAction();
        if (action == null || !btActions.contains(action)) return;

        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
            final int adapterState =
                    intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
            if (adapterState == BluetoothAdapter.STATE_OFF
                    || adapterState == BluetoothAdapter.STATE_TURNING_OFF) {
                stopPodsService(context);
            }
            return;
        }

        final BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
            if (device == null || isPods(device)) {
                stopPodsService(context);
            }
            return;
        }
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) {
            if (device != null) {
                startPodsService(context, device);
            }
            return;
        }

        if (device == null) return;
        final int state;
        if (BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED.equals(action)) {
            state = intent.getIntExtra(
                    BluetoothAdapter.EXTRA_CONNECTION_STATE, BluetoothAdapter.ERROR);
        } else {
            state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothAdapter.ERROR);
        }
        btProfileChanges(context, state, device);
    }

    public static boolean isPods(BluetoothDevice device) {
        if (device == null) {
            return false;
        }
        final ParcelUuid[] uuids = device.getUuids();
        if (uuids == null) {
            return false;
        }
        for (ParcelUuid uuid : uuids) {
            if (PodsUUIDS.contains(uuid)) {
                return true;
            }
        }
        return false;
    }

    private void startPodsService(Context context, BluetoothDevice device) {
        if (!isPods(device)) {
            return;
        }
        final Intent intent = new Intent(context, PodsService.class);
        intent.putExtra(BluetoothDevice.EXTRA_DEVICE, device);
        context.startServiceAsUser(intent, UserHandle.CURRENT);
    }

    private void stopPodsService(Context context) {
        context.stopServiceAsUser(new Intent(context, PodsService.class), UserHandle.CURRENT);
    }

    private void btProfileChanges(Context context, int state, BluetoothDevice device) {
        switch (state) {
            case BluetoothProfile.STATE_CONNECTED:
                startPodsService(context, device);
                break;
            case BluetoothProfile.STATE_DISCONNECTING:
            case BluetoothProfile.STATE_DISCONNECTED:
                stopPodsService(context);
                break;
        }
    }
}
