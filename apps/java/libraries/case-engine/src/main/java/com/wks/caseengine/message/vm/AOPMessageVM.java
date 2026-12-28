package com.wks.caseengine.message.vm;

import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Configuration
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Data
public class AOPMessageVM {
	
	private  int code;
	private String message ;
	private Object data ;

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private String exportId;

	public AOPMessageVM(int code, String message, Object data) {
		this.code = code;
		this.message = message;
		this.data = data;
	}

}
