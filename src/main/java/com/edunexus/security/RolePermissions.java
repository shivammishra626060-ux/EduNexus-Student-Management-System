package com.edunexus.security;

import com.edunexus.model.Role;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class RolePermissions {
    public enum Module {
        OVERVIEW,
        PROFILE,
        USERS,
        STUDENTS,
        TEACHERS,
        COURSES,
        ATTENDANCE,
        EXAMS,
        RESULTS,
        FEES,
        PAYMENTS,
        BACKUP
    }

    public enum Action {
        READ,
        CREATE,
        UPDATE,
        DELETE,
        EXPORT
    }

    private static final Map<Role, Map<Module, Set<Action>>> PERMISSIONS = createPermissions();

    private RolePermissions() {
    }

    public static boolean allows(Role role, Module module, Action action) {
        if (role == null || module == null || action == null) {
            return false;
        }
        return PERMISSIONS.get(role).getOrDefault(module, Set.of()).contains(action);
    }

    public static Set<Module> visibleModules(Role role) {
        if (role == null) {
            return Set.of();
        }
        return Set.copyOf(PERMISSIONS.get(role).keySet());
    }

    private static Map<Role, Map<Module, Set<Action>>> createPermissions() {
        Map<Role, Map<Module, Set<Action>>> permissions = new EnumMap<>(Role.class);
        Map<Module, Set<Action>> admin = new EnumMap<>(Module.class);
        for (Module module : Module.values()) {
            admin.put(module, EnumSet.allOf(Action.class));
        }
        permissions.put(Role.ADMIN, Map.copyOf(admin));

        Map<Module, Set<Action>> teacher = new EnumMap<>(Module.class);
        allow(teacher, Module.OVERVIEW, Action.READ);
        allow(teacher, Module.PROFILE, Action.READ);
        allow(teacher, Module.COURSES, Action.READ, Action.EXPORT);
        allow(teacher, Module.STUDENTS, Action.READ, Action.EXPORT);
        allow(teacher, Module.ATTENDANCE, Action.READ, Action.CREATE, Action.UPDATE, Action.EXPORT);
        allow(teacher, Module.EXAMS, Action.READ, Action.CREATE, Action.UPDATE, Action.EXPORT);
        allow(teacher, Module.RESULTS, Action.READ, Action.CREATE, Action.UPDATE, Action.EXPORT);
        permissions.put(Role.TEACHER, Map.copyOf(teacher));

        Map<Module, Set<Action>> student = new EnumMap<>(Module.class);
        allow(student, Module.OVERVIEW, Action.READ);
        allow(student, Module.PROFILE, Action.READ);
        allow(student, Module.COURSES, Action.READ, Action.EXPORT);
        allow(student, Module.ATTENDANCE, Action.READ, Action.EXPORT);
        allow(student, Module.RESULTS, Action.READ, Action.EXPORT);
        allow(student, Module.FEES, Action.READ, Action.EXPORT);
        allow(student, Module.PAYMENTS, Action.READ, Action.EXPORT);
        permissions.put(Role.STUDENT, Map.copyOf(student));
        return Map.copyOf(permissions);
    }

    private static void allow(Map<Module, Set<Action>> permissions, Module module, Action... actions) {
        permissions.put(module, Set.copyOf(EnumSet.copyOf(java.util.List.of(actions))));
    }
}
