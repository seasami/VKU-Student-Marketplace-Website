package com.studentmarketplace.services;

public enum AuthMode {
    LOCAL, HYBRID, GOOGLE;

    public boolean googleEnabled() { return this != LOCAL; }
    public boolean localStudents() { return this != GOOGLE; }
}
