package client.command.commands.gm0;

import client.Client;
import client.command.Command;

public class JobAdvanceCommand extends Command {
    public JobAdvanceCommand() {
        setDescription("快速完成冒险家二转、三转或四转。");
    }

    @Override
    public void execute(Client client, String[] params) {
        if (client.getPlayer() == null || client.getCM() != null || client.getQM() != null) {
            return;
        }
        client.getAbstractPlayerInteraction().openNpc(1022000, "job_advance");
    }
}
