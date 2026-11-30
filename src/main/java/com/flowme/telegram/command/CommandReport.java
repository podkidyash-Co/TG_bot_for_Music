package com.flowme.telegram.command;

import com.flowme.core.report.ReportDialog;
import com.flowme.telegram.model.BotReply;
import com.flowme.telegram.model.IncomingMessage;

public class CommandReport extends AbstractCommand {

    private final ReportDialog dialog;

    public CommandReport(ReportDialog dialog) {
        super("/report", "Сообщить о проблеме");
        this.dialog = dialog;
    }

    @Override
    protected BotReply execute(IncomingMessage message) {
        return BotReply.text(dialog.start(message.userId()));
    }
}