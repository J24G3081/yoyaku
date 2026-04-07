package com.example.demo;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class Controller_yoyaku {
	List<List<Integer>>weeks = new ArrayList<>();
	
	public  void yoyaku() {
		weeks.clear();
		
		for(int i = 0; i < 5; i++) {
			weeks.add(new ArrayList<>());
		}
		for(int i = 0; i < 31; i++) {
			int num = i / 7;
			weeks.get(num).add(i+1);
			
		}
	}
	private List<String> kyaku = new ArrayList<>();
	@GetMapping("/")
	public String index(
			@RequestParam(name="week", defaultValue="0") int week,Model model) {
		yoyaku(); 

	    model.addAttribute("week", week);
	    model.addAttribute("days", weeks.get(week)); // ← 今の週だけ渡す
	    model.addAttribute("cos" , kyaku);
		return "index";
	    
	}
	@PostMapping("/add")
	public String add(@RequestParam String title) {
		kyaku.add(title);
		return "redirect:/";
	}
	@PostMapping("/delete")
	public String remove(@RequestParam int index) {
		kyaku.remove(index);
		return "redirect:/";
	}
	
}
