package com.chaoshelper.all.main.module.modules;

import com.chaoshelper.Client;
import com.chaoshelper.all.main.module.modules.impl.chat.ChatChecker;
import com.chaoshelper.all.main.module.modules.impl.misc.Interface;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoDetect;
import com.chaoshelper.api.events.list.EventKey;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Modules {
    private final Map<Class<? extends Module>, Module> byClass = new LinkedHashMap<>();
    private final List<Module> modules = new ArrayList<>();

    public Modules() {
        add(
                AutoBan.INSTANCE,
                AutoDetect.INSTANCE,
                ChatChecker.INSTANCE,
                Interface.INSTANCE
        );
        Client.EVENTS.register(this);
    }

    public void add(Module... modules) {
        for (Module m : modules) {
            byClass.put(m.getClass(), m);
            this.modules.add(m);
        }
        sync();
    }

    public void unregister(Module... modules) {
        for (Module m : modules) {
            byClass.remove(m.getClass());
            this.modules.remove(m);
        }
        sync();
    }

    private void sync() {
        modules.sort(Comparator.comparing(Module::getName));
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(String name) {
        for (Module m : modules) {
            if (m.getName().equalsIgnoreCase(name)) {
                return (T) m;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> clazz) {
        return (T) byClass.get(clazz);
    }

    public List<Module> get(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) {
            if (m.getCategory() == category) out.add(m);
        }
        return out;
    }

    public List<Module> getModules() {
        return modules;
    }

    public void onEvent(EventKey event) {
        if (Module.mc.currentScreen != null) {
            return;
        }
        for (Module module : modules) {
            if (module.getKey() != -1 && module.getKey() == event.getKey()) {
                if (module.getBindType() == Module.BindType.PRESS && event.getAction() == 1) {
                    module.toggle();
                } else if (module.getBindType() == Module.BindType.HOLD) {
                    if (event.getAction() == 1) {
                        module.setEnabled(true);
                    } else if (event.getAction() == 0) {
                        module.setEnabled(false);
                    }
                }
            }
        }
    }
}
