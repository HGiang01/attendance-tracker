export const mockAssignments = [
  {
    id: "position_id",
    label: "position",
    options: [
      { label: "developer", id: "11111111-1111-1111-1111-111111111101" },
      { label: "surveyor", id: "11111111-1111-1111-1111-111111111102" },
      { label: "admin", id: "11111111-1111-1111-1111-111111111103" },
      { label: "head", id: "11111111-1111-1111-1111-111111111104" },
    ],
  },
  {
    id: "manager_id",
    label: "manager",
    options: [
      { name: "Nguyễn Minh Tuấn", id: "22222222-2222-2222-2222-222222222201" },
      { name: "Lê Hoàng Nam", id: "22222222-2222-2222-2222-222222222202" },
      { name: "Trần Quốc Bảo", id: "22222222-2222-2222-2222-222222222203" },
    ],
  },
  {
    id: "default_project_id",
    label: "project",
    options: [
      {
        label: "infra",
        id: "33333333-3333-3333-3333-333333333301",
      },
      {
        label: "survey",
        id: "33333333-3333-3333-3333-333333333302",
      },
      {
        label: "station",
        id: "33333333-3333-3333-3333-333333333303",
      },
    ],
  },
] as const
