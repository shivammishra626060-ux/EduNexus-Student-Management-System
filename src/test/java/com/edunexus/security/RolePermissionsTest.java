package com.edunexus.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edunexus.model.Role;
import com.edunexus.security.RolePermissions.Action;
import com.edunexus.security.RolePermissions.Module;
import com.edunexus.ui.RoleDashboardFrame;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RolePermissionsTest {
    @Test
    void grantsOnlyTheApprovedRoleActions() {
        assertTrue(RolePermissions.allows(Role.ADMIN, Module.USERS, Action.DELETE));
        assertTrue(RolePermissions.allows(Role.TEACHER, Module.ATTENDANCE, Action.UPDATE));
        assertTrue(RolePermissions.allows(Role.TEACHER, Module.RESULTS, Action.CREATE));
        assertFalse(RolePermissions.allows(Role.TEACHER, Module.EXAMS, Action.DELETE));
        assertFalse(RolePermissions.allows(Role.TEACHER, Module.RESULTS, Action.DELETE));
        assertFalse(RolePermissions.allows(Role.TEACHER, Module.FEES, Action.READ));
        assertFalse(RolePermissions.allows(Role.TEACHER, Module.STUDENTS, Action.UPDATE));
        assertTrue(RolePermissions.allows(Role.STUDENT, Module.FEES, Action.READ));
        assertTrue(RolePermissions.allows(Role.STUDENT, Module.PAYMENTS, Action.EXPORT));
        assertFalse(RolePermissions.allows(Role.STUDENT, Module.PAYMENTS, Action.CREATE));
        assertFalse(RolePermissions.allows(Role.STUDENT, Module.USERS, Action.READ));
        assertFalse(RolePermissions.allows(null, Module.STUDENTS, Action.READ));
    }

    @Test
    void exposesDistinctRoleNavigationModules() {
        assertEquals(Set.of(Module.OVERVIEW, Module.PROFILE, Module.COURSES, Module.STUDENTS,
                        Module.ATTENDANCE, Module.EXAMS, Module.RESULTS),
                Set.copyOf(RoleDashboardFrame.navigationModules(Role.TEACHER)));
        assertEquals(Set.of(Module.OVERVIEW, Module.PROFILE, Module.COURSES, Module.ATTENDANCE,
                        Module.RESULTS, Module.FEES, Module.PAYMENTS),
                Set.copyOf(RoleDashboardFrame.navigationModules(Role.STUDENT)));
        assertFalse(RoleDashboardFrame.navigationModules(Role.TEACHER).contains(Module.USERS));
    }
}
