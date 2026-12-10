package org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration;

public class BDTeamRes {
    private String code;
    private String name;
    private String description;

    public BDTeamRes() {
    }

    public BDTeamRes(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
