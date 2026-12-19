package com.wks.caseengine.dto;

import java.util.Date;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class ShutdownGradeWiseDTO {

	private String id;
	private String discription;
	private String product;
	private UUID productId;
	private String productName;
	private String month;
	private Date maintStartDateTime;
	private Date maintEndDateTime;
	private Integer durationInMins;
	private Double durationInHrs;
	private Double rate;
	private String remark;
	private String audityear;
	private Integer displayOrder;
	private Date createdOn;
	private String plantMaintenanceTransactionName;
	private String lineId;
	private String saveStatus;
	private String errDescription;
}
