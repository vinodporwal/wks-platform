package com.wks.caseengine.cpp.service;

import java.io.IOException;

import com.wks.caseengine.message.vm.AOPMessageVM;

public interface IntersiteSteamTransferMonthlyService {

    AOPMessageVM getIntersiteSteamTransferMonthly(String financialYear);

    byte[] exportIntersiteSteamTransferMonthly(String financialYear) throws IOException;
}
