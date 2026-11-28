package com.djonique.cashbackadvbot.bot.state;

public enum DialogState {
    IDLE,
    CHOOSING_BANK,
    CHOOSING_CATEGORIES,
    ENTERING_PERCENT,
    AWAITING_CARD_QUERY,
    ENTERING_DONATION_AMOUNT
}
