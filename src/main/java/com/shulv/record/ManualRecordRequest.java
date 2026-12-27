package com.shulv.record;

import javax.validation.constraints.NotBlank;

public class ManualRecordRequest {

    @NotBlank(message = "请填写开始时间")
    public String startTime;

    @NotBlank(message = "请填写结束时间")
    public String endTime;
}
